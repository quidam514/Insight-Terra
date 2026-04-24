#!/usr/bin/env python3
"""Convert PlantRecog TF.js Layers artifacts into Android-ready TFLite assets."""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import shutil
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image
import tensorflow as tf
import tf_keras


SUPPORTED_DTYPES = {
    "float16": np.float16,
    "float32": np.float32,
    "int32": np.int32,
    "uint8": np.uint8,
    "uint16": np.uint16,
    "bool": np.bool_,
}
MODEL_INPUT_SIZE = 224
TOP_K = 5
RANDOM_VALIDATION_SAMPLES = 8
IMAGE_VALIDATION_LIMIT = 4
PARITY_TOLERANCE = 1e-4


@dataclass(frozen=True)
class WeightEntry:
    name: str
    data: np.ndarray


def parse_args() -> argparse.Namespace:
    repo_root = Path(__file__).resolve().parents[2]
    default_source = repo_root / "References" / "PlantRecog-2.0.0" / "server" / "tfjs-models" / "v0.3.5"
    default_output = repo_root / "core" / "vision" / "src" / "main" / "assets" / "plant_id_seed"
    return argparse.ArgumentParser(description=__doc__).parse_args(
        namespace=argparse.Namespace(
            source_dir=default_source,
            output_root=default_output,
            asset_version="0.3.5-tflite.1",
            asset_revision="build.1",
            required_app_version="0.1.0",
            source_channel="bundled-seed",
        ),
    )


def read_json(path: Path) -> dict:
    return json.loads(path.read_text(encoding="utf-8"))


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        while True:
            chunk = handle.read(1024 * 1024)
            if not chunk:
                break
            digest.update(chunk)
    return digest.hexdigest()


def normalize_weight_name(name: str) -> str:
    return name[:-2] if name.endswith(":0") else name


def read_weight_entries(model_json: dict, source_dir: Path) -> list[WeightEntry]:
    manifest = model_json["weightsManifest"]
    entries: list[WeightEntry] = []
    for group in manifest:
        combined = bytearray()
        for relative_path in group["paths"]:
            combined.extend((source_dir / relative_path).read_bytes())
        offset = 0
        buffer = bytes(combined)
        for weight in group["weights"]:
            dtype_name = weight["dtype"]
            if dtype_name not in SUPPORTED_DTYPES:
                raise ValueError(f"Unsupported weight dtype: {dtype_name}")
            dtype = np.dtype(SUPPORTED_DTYPES[dtype_name])
            shape = tuple(weight["shape"])
            count = int(np.prod(shape))
            byte_length = count * dtype.itemsize
            array = np.frombuffer(buffer, dtype=dtype, count=count, offset=offset).reshape(shape).copy()
            entries.append(WeightEntry(name=weight["name"], data=array))
            offset += byte_length
        if offset != len(buffer):
            raise ValueError(f"Weight manifest did not fully consume shard payload for {group['paths']}")
    return entries


def build_model(model_json: dict, weight_entries: list[WeightEntry]) -> tf_keras.Model:
    model_config = model_json["modelTopology"]["model_config"]
    model = tf_keras.models.model_from_json(json.dumps(model_config))
    weights_by_name = {entry.name: entry.data for entry in weight_entries}
    ordered_weights: list[np.ndarray] = []
    for layer in model.layers:
        for weight in layer.weights:
            normalized_name = normalize_weight_name(weight.name)
            if normalized_name in weights_by_name:
                ordered_weights.append(weights_by_name[normalized_name])
                continue
            parts = normalized_name.split("/")
            shortened_name = "/".join(parts[:-2] + [parts[-1]])
            if shortened_name not in weights_by_name:
                raise KeyError(f"Missing TF.js weight for {normalized_name}")
            ordered_weights.append(weights_by_name[shortened_name])
    model.set_weights(ordered_weights)
    return model


def load_ordered_labels(classes_json: dict[str, int]) -> list[str]:
    labels = sorted(classes_json.items(), key=lambda item: item[1])
    return [label for label, _ in labels]


def preprocess_image(path: Path) -> np.ndarray:
    image = Image.open(path).convert("RGB").resize((MODEL_INPUT_SIZE, MODEL_INPUT_SIZE), Image.Resampling.BILINEAR)
    pixels = np.asarray(image, dtype=np.float32)
    normalized = (pixels - 127.5) / 127.5
    return normalized[np.newaxis, ...]


def run_tf_model(model: tf_keras.Model, input_tensor: np.ndarray) -> np.ndarray:
    return np.asarray(model(input_tensor, training=False))[0]


def build_tflite(model: tf_keras.Model) -> bytes:
    converter = tf.lite.TFLiteConverter.from_keras_model(model)
    converter.optimizations = []
    return converter.convert()


def run_tflite_model(model_content: bytes, input_tensor: np.ndarray) -> np.ndarray:
    interpreter = tf.lite.Interpreter(model_content=model_content)
    interpreter.allocate_tensors()
    input_details = interpreter.get_input_details()[0]
    output_details = interpreter.get_output_details()[0]
    interpreter.set_tensor(input_details["index"], input_tensor.astype(np.float32))
    interpreter.invoke()
    return interpreter.get_tensor(output_details["index"])[0]


def top_k_indices(probabilities: np.ndarray, top_k: int = TOP_K) -> list[int]:
    return list(np.argsort(probabilities)[::-1][:top_k])


def validate_parity(model: tf_keras.Model, tflite_content: bytes, image_samples: list[Path]) -> None:
    rng = np.random.default_rng(seed=17)
    for sample_index in range(RANDOM_VALIDATION_SAMPLES):
        random_tensor = rng.uniform(low=-1.0, high=1.0, size=(1, MODEL_INPUT_SIZE, MODEL_INPUT_SIZE, 3)).astype(np.float32)
        compare_outputs(
            sample_name=f"random-{sample_index}",
            tf_output=run_tf_model(model, random_tensor),
            tflite_output=run_tflite_model(tflite_content, random_tensor),
        )

    for sample_path in image_samples[:IMAGE_VALIDATION_LIMIT]:
        input_tensor = preprocess_image(sample_path)
        compare_outputs(
            sample_name=sample_path.name,
            tf_output=run_tf_model(model, input_tensor),
            tflite_output=run_tflite_model(tflite_content, input_tensor),
        )


def compare_outputs(sample_name: str, tf_output: np.ndarray, tflite_output: np.ndarray) -> None:
    tf_top = top_k_indices(tf_output)
    tflite_top = top_k_indices(tflite_output)
    if tf_top != tflite_top:
        raise ValueError(f"TFLite top-{TOP_K} mismatch for {sample_name}: {tf_top} != {tflite_top}")
    max_delta = float(np.max(np.abs(tf_output - tflite_output)))
    if max_delta > PARITY_TOLERANCE:
        raise ValueError(f"TFLite score delta too high for {sample_name}: {max_delta}")


def collect_validation_images(repo_root: Path) -> list[Path]:
    image_root = repo_root / "References" / "PlantRecog-2.0.0" / "images"
    if not image_root.exists():
        return []
    return sorted(
        path for path in image_root.iterdir() if path.is_file() and path.suffix.lower() in {".png", ".jpg", ".jpeg"}
    )


def bundle_checksum(file_checksums: list[str]) -> str:
    digest = hashlib.sha256()
    for checksum in sorted(file_checksums):
        digest.update(checksum.encode("utf-8"))
    return digest.hexdigest()


def publish_assets(
    output_root: Path,
    asset_version: str,
    required_app_version: str,
    source_channel: str,
    asset_revision: str,
    tflite_content: bytes,
    labels: list[str],
) -> None:
    version_dir = output_root / asset_version
    staging_root = output_root.parent / f"{output_root.name}-staging"
    if staging_root.exists():
        shutil.rmtree(staging_root)
    if version_dir.exists():
        shutil.rmtree(version_dir)
    staging_version_dir = staging_root / asset_version
    staging_version_dir.mkdir(parents=True, exist_ok=True)

    model_name = "plantrecog-flower-v0.3.5.tflite"
    labels_name = "labels.txt"
    model_path = staging_version_dir / model_name
    labels_path = staging_version_dir / labels_name
    model_path.write_bytes(tflite_content)
    labels_path.write_text("\n".join(labels) + "\n", encoding="utf-8")

    file_descriptors = []
    file_checksums = []
    total_size = 0
    for path in (model_path, labels_path):
        checksum = sha256_file(path)
        size_bytes = path.stat().st_size
        total_size += size_bytes
        file_checksums.append(checksum)
        file_descriptors.append(
            {
                "fileName": path.name,
                "sizeBytes": size_bytes,
                "checksum": checksum,
            }
        )

    manifest = {
        "assetId": "plantrecog-offline-plant-id",
        "assetType": "plant_identification",
        "displayName": "PlantRecog Offline Plant ID",
        "summary": "Offline flower-domain classifier for INSIGHT TERRA Plant ID cards and follow-up reasoning.",
        "version": asset_version,
        "revision": asset_revision,
        "sizeBytes": total_size,
        "checksum": bundle_checksum(file_checksums),
        "offlineReady": True,
        "requiredAppVersion": required_app_version,
        "storageFootprintBytes": total_size,
        "sourceChannel": source_channel,
        "modelFileName": model_name,
        "labelsFileName": labels_name,
        "files": file_descriptors,
        "inputTensorShape": [1, MODEL_INPUT_SIZE, MODEL_INPUT_SIZE, 3],
        "normalization": "(pixel - 127.5) / 127.5",
        "outputSemantics": "softmax probabilities over 299 ordered flower labels",
        "topK": TOP_K,
    }
    (staging_root / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")

    output_root.mkdir(parents=True, exist_ok=True)
    if output_root.exists():
        for child in output_root.iterdir():
            if child.is_dir():
                shutil.rmtree(child)
            else:
                child.unlink()
    for child in staging_root.iterdir():
        destination = output_root / child.name
        if child.is_dir():
            shutil.copytree(child, destination)
        else:
            shutil.copy2(child, destination)
    shutil.rmtree(staging_root)


def main() -> None:
    args = parse_args()
    repo_root = Path(__file__).resolve().parents[2]
    source_dir: Path = args.source_dir
    output_root: Path = args.output_root

    model_json = read_json(source_dir / "model.json")
    classes_json = read_json(source_dir / "classes.json")
    weight_entries = read_weight_entries(model_json, source_dir)
    model = build_model(model_json, weight_entries)
    labels = load_ordered_labels(classes_json)
    if model.output_shape[-1] != len(labels):
        raise ValueError(f"Output class count mismatch: model={model.output_shape[-1]} labels={len(labels)}")

    tflite_content = build_tflite(model)
    validation_images = collect_validation_images(repo_root)
    validate_parity(model, tflite_content, validation_images)

    publish_assets(
        output_root=output_root,
        asset_version=args.asset_version,
        required_app_version=args.required_app_version,
        source_channel=args.source_channel,
        asset_revision=args.asset_revision,
        tflite_content=tflite_content,
        labels=labels,
    )
    print(f"Published Plant ID assets to {output_root}")


if __name__ == "__main__":
    os.environ.setdefault("TF_CPP_MIN_LOG_LEVEL", "2")
    main()

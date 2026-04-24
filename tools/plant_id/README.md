# Plant ID Conversion

This toolchain rebuilds the PlantRecog TF.js Layers model into an Android-ready
TensorFlow Lite bundle for INSIGHT TERRA.

## Source

- Reference repo: `References/PlantRecog-2.0.0`
- Model source: `server/tfjs-models/v0.3.5/model.json`
- Labels source: `server/tfjs-models/v0.3.5/classes.json`

## Runtime Contract

- Input tensor shape: `1 x 224 x 224 x 3`
- Image resize: bilinear resize to `224 x 224`
- Pixel normalization: `(pixel - 127.5) / 127.5`
- Output tensor: `1 x 299` softmax probabilities
- Label ordering: sorted by the integer index from `classes.json`
- Ranking: top-`k` extracted by descending probability, with `k = 5`

## Build

Create a Python virtual environment and install the pinned dependencies:

```bash
python3 -m venv /tmp/insight-terra-plant-id-venv
source /tmp/insight-terra-plant-id-venv/bin/activate
python -m pip install --upgrade pip setuptools wheel
python -m pip install -r tools/plant_id/requirements.txt
```

Run the conversion:

```bash
python tools/plant_id/convert_plantrecog_to_tflite.py
```

The script writes:

- `core/vision/src/main/assets/plant_id_seed/manifest.json`
- `core/vision/src/main/assets/plant_id_seed/<asset-version>/plantrecog-flower-v0.3.5.tflite`
- `core/vision/src/main/assets/plant_id_seed/<asset-version>/labels.txt`

## Validation

The script validates TensorFlow vs TFLite parity before publishing assets.

- Random tensor checks: exact top-5 class ordering and bounded score delta
- Image checks: repo-local PNG/JPG assets are preprocessed through the same
  `224 x 224` normalization path and compared across both runtimes

If parity fails, the script exits non-zero and does not publish a manifest.

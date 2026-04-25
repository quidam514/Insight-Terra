# Plant ID Conversion

This toolchain converts PlantRecog TF.js Layers artifacts into Android-ready TFLite assets for Insight Terra.

## Required Source Layout

The conversion script currently uses fixed defaults and expects:

- `References/PlantRecog-2.0.0/server/tfjs-models/v0.3.5/model.json`
- `References/PlantRecog-2.0.0/server/tfjs-models/v0.3.5/classes.json`

If `References/PlantRecog-2.0.0` is missing, place the source repo at that path before running conversion.

## Runtime Contract

- input tensor: `1 x 224 x 224 x 3`
- resize: bilinear to `224 x 224`
- normalization: `(pixel - 127.5) / 127.5`
- output: softmax probabilities across ordered labels
- ranking: top-`5`

## Build And Conversion

```bash
python3 -m venv /tmp/insight-terra-plant-id-venv
source /tmp/insight-terra-plant-id-venv/bin/activate
python -m pip install --upgrade pip setuptools wheel
python -m pip install -r tools/plant_id/requirements.txt

python tools/plant_id/convert_plantrecog_to_tflite.py
```

Outputs:

- `core/vision/src/main/assets/plant_id_seed/manifest.json`
- `core/vision/src/main/assets/plant_id_seed/<asset-version>/plantrecog-flower-v0.3.5.tflite`
- `core/vision/src/main/assets/plant_id_seed/<asset-version>/labels.txt`

## Validation Behavior

The script runs parity checks before publishing assets:

- random tensor comparisons (TF vs TFLite)
- image-based comparisons for available sample images

If parity fails, the script exits non-zero and does not publish output assets.

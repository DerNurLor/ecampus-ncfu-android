# Third-party notices

## Bundled libraries and assets

- **Leaflet 1.9.4:** interactive maps. See the [BSD 2-Clause license](app/src/main/assets/leaflet/LICENSE).
- **PDF.js:** PDF reading. See the [Apache 2.0 license](app/src/main/assets/pdfjs/LICENSE) and the component-specific notices in `app/src/main/assets/pdfjs/web/`.
- **PDFBox-Android:** PDF processing, Apache 2.0.
- **TensorFlow Lite:** on-device inference runtime, Apache 2.0.
- **AndroidX Core:** Android compatibility library, Apache 2.0.

Campus map imagery and university content come from their respective providers. They are not granted a license by this repository.

## Local-only verification model

Some development copies contain a locally extracted Ultralytics YOLOv8-derived model at `app/src/main/assets/models/captcha.tflite`. Its metadata references AGPL-3.0; this is not confirmation of redistribution rights for the weights. The model path is excluded from Git. Use a clean checkout for public builds so the local file is not bundled. The app still offers manual code entry without the model.

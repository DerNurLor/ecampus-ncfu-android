# Third-party notices

My eCampus project code is licensed under [GPL-3.0-or-later](LICENSE),
meaning GNU GPL version 3 or (at your option) any later version. This grant
does not relicense third-party libraries, fonts, or assets.

## Bundled libraries and assets

- **Leaflet 1.9.4:** interactive maps. See the [BSD 2-Clause license](app/src/main/assets/leaflet/LICENSE).
- **PDF.js:** PDF reading. See the [Apache 2.0 license](app/src/main/assets/pdfjs/LICENSE) and the component-specific notices in `app/src/main/assets/pdfjs/web/`.
- **PDFBox-Android:** PDF processing, Apache 2.0.
- **AndroidX Core:** Android compatibility library, Apache 2.0.

Campus map imagery and university content come from their respective providers. They are not granted a license by this repository.

## Verification code

Current public builds use the university’s manual verification flow. Neither a verification model nor its inference runtime is included. This does not change session handling or where credentials are sent.

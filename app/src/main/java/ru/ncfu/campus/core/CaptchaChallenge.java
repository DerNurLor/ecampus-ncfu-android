package ru.ncfu.campus.core;

public final class CaptchaChallenge {
    private final byte[] image;
    private final String contentType;

    public CaptchaChallenge(byte[] image, String contentType) {
        this.image = image.clone();
        this.contentType = contentType == null ? "application/octet-stream" : contentType;
    }

    public byte[] image() { return image.clone(); }
    public String contentType() { return contentType; }
}

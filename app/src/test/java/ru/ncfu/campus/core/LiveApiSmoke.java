package ru.ncfu.campus.core;

/** Anonymous, opt-in live check. It never submits credentials or mutates upstream state. */
public final class LiveApiSmoke {
    public static void main(String[] args) throws Exception {
        EcampusApi api = new EcampusApi(new JdkHttpTransport(15_000, 45_000));
        CaptchaChallenge challenge = api.beginLogin();
        if (challenge.image().length < 32) throw new AssertionError("CAPTCHA was unexpectedly small");
        System.out.println("LiveApiSmoke: login page + CAPTCHA passed ("
                + challenge.image().length + " bytes, " + challenge.contentType() + ")");
    }
}

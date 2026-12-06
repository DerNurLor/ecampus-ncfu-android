package ru.ncfu.campus.core;

import java.io.IOException;

public interface HttpTransport {
    HttpResponse execute(HttpRequest request) throws IOException;
    void clearSession();
}

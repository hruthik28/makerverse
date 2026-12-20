package com.makerverse.platform.projects;

/** Only reflect bounded identifier names in validation errors. */
final class RequestFieldPath {
    private RequestFieldPath() { }

    static String unknown(String field) {
        return field != null && field.matches("[A-Za-z][A-Za-z0-9_]{0,63}") ? "/" + field : "/";
    }
}

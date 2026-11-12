package com.fundtrack.storage;

import java.io.IOException;
import java.io.InputStream;

/** Where attachment bytes live: the local disk in development, Amazon S3 in AWS. */
public interface FileStorage {

    void put(String key, InputStream content, long size, String contentType) throws IOException;

    InputStream get(String key) throws IOException;
}

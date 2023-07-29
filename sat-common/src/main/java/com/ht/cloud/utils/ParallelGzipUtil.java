package com.ht.cloud.utils;

import com.ht.cloud.parallel.gzip.ParallelGZIPOutputStream;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2023-07-29
 **/

@Slf4j
public class ParallelGzipUtil {
    public static byte[] compress(byte[] content) throws Exception {
        // Create a ByteArrayOutputStream to store the compressed output
        ByteArrayOutputStream outStream = new ByteArrayOutputStream();

        // Create an InputStream from the input byte array
        try (ByteArrayInputStream inStream = new ByteArrayInputStream(content)) {

            // Initialize compressor by binding it to our ByteArrayOutputStream
            try (ParallelGZIPOutputStream parallelGZIPOutputStream = new ParallelGZIPOutputStream(outStream)) {

                // use buffer to read and write
                byte[] buffer = new byte[524288];
                int bytesRead;
                while ((bytesRead = inStream.read(buffer)) != -1) { // -1 means EOF
                    parallelGZIPOutputStream.write(buffer, 0, bytesRead);
                }

                // No need to manually close the streams,
                // as try-with-resources will automatically do this.
            }
        }

        // Return the compressed data as a byte array
        return outStream.toByteArray();
    }
}

package com.ht.cloud.utils;

import com.ht.cloud.parallel.gzip.ParallelGZIPOutputStream;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2023-07-29
 **/

@Slf4j
public class ParallelGzipUtil {
    /**
     * 压缩给定的字符串。
     *
     * @param content 要压缩的字符串
     * @return 压缩后的字节数组
     * @throws Exception 如果压缩过程中出现异常
     */
    public static byte[] compress(String content) throws Exception {
        return compress(StrUtil.bytes(content, StandardCharsets.UTF_8));
    }

    /**
     * 压缩给定的字节数组。
     *
     * @param content 要压缩的字节数组
     * @return 压缩后的字节数组
     * @throws Exception 如果在压缩过程中发生异常，则抛出异常
     */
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

    /**
     * 判断给定的字节数组是否包含gzip压缩数据。
     *
     * @param data 要检查的字节数组
     * @return 如果数据是gzip压缩数据，返回true；否则返回false
     */
    public static boolean isGzipData(byte[] data) {
        if (data == null || data.length < 2) {
            return false;
        }

        // Gzip文件的标识头前两个字节通常是0x1F和0x8B
        return (data[0] == (byte) 0x1F) && (data[1] == (byte) 0x8B);
    }
}

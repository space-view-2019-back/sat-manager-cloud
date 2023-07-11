package com.ht.cloud.utils;

import cn.hutool.core.date.TimeInterval;
import io.airlift.compress.zstd.ZstdCompressor;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;
import java.util.zip.GZIPOutputStream;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2023-06-15
 **/

@Slf4j
public class GzipUtil {
    public static void main(String[] args) throws IOException, InterruptedException, ExecutionException {
        String fileContent = FileUtil.readString("E:\\Download\\《仙逆》.txt", StandardCharsets.UTF_8);
        byte[] originalUncompressed = fileContent.getBytes(StandardCharsets.UTF_8); // 生成大量数据，用于示例

        TimeInterval timer = DateUtil.timer();
        timer.start("zstd压缩");
        ZstdCompressor zstdCompressor = new ZstdCompressor();
        byte[] compressed = new byte[zstdCompressor.maxCompressedLength(originalUncompressed.length)];
        int compressedLength = zstdCompressor.compress(originalUncompressed, 0, originalUncompressed.length, compressed, 0, compressed.length);
        log.info("zstd压缩{}ms", timer.intervalMs("zstd压缩"));

        timer.start("原始的gzip压缩");
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        GZIPOutputStream gzip1 = new GZIPOutputStream(bos);
        gzip1.write(originalUncompressed);
        gzip1.close();
        byte[] compressedData1 = bos.toByteArray();
        bos.close();
        log.info("原始的gzip压缩耗时{}ms", timer.intervalMs("原始的gzip压缩"));


        // 打印压缩后的数据大小
        // log.info("压缩率{}%", compressedData.length * 1.0 / inputData.length * 100);
    }
}

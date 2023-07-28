package com.ht.cloud.config;

import cn.hutool.core.collection.CollectionUtil;
import com.aayushatharva.brotli4j.Brotli4jLoader;
import com.aayushatharva.brotli4j.encoder.BrotliOutputStream;
import com.aayushatharva.brotli4j.encoder.Encoder;
import com.ht.cloud.constant.SystemGlobalConstant;
import lombok.extern.slf4j.Slf4j;
import org.reactivestreams.Publisher;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferFactory;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

/**
 * @program: sat-manager-cloud-per
 * @description: 拦截网关返回的请求并做修饰
 * @author: JiachengLai
 * @create: 2022-06-29
 **/
@Slf4j
public class ResponseDecorator extends ServerHttpResponseDecorator {
    public ResponseDecorator(ServerHttpResponse delegate) {
        super(delegate);
    }

    @Override
    @SuppressWarnings(value = "unchecked")
    public Mono<Void> writeWith(Publisher<? extends DataBuffer> body) {

        if (body instanceof Flux) {
            Flux<DataBuffer> fluxBody = (Flux<DataBuffer>) body;
            /* 如果不是application/json类型数据，则可能为二进制数据直接返回 */
            HttpHeaders responseHeaders = getDelegate().getHeaders();
            List<String> contentType = responseHeaders.get("Content-Type");
            if (CollectionUtil.isEmpty(contentType)
                    || !contentType.contains("application/json")) {
                return super.writeWith(body);
            }
            return super.writeWith(fluxBody.buffer().map(dataBuffers -> {
                DataBufferFactory dataBufferFactory = new DefaultDataBufferFactory();
                DataBuffer join = dataBufferFactory.join(dataBuffers);

                byte[] content = new byte[join.readableByteCount()];
                join.read(content);
                DataBufferUtils.release(join);// 释放掉内存

                /* 修改响应体 */
                List<String> systemTag = responseHeaders.get("SystemTag");
                if (CollectionUtil.isNotEmpty(systemTag)
                        && SystemGlobalConstant.SYSTEM_TAG.equals(systemTag.get(0))) {
                    try {
                        content = encodeByBrotli(content);
                    } catch (Exception e) {
                        log.error("接口数据进行brotli压缩失败！", e);
                    }
                    responseHeaders.set("Content-Encoding", "br");
                }

                responseHeaders.setContentLength(content.length);
                return bufferFactory().wrap(content);
            }));
        }
        return super.writeWith(body);
    }

    private byte[] encodeByBrotli(byte[] content) throws Exception {
        // Load the native library
        Brotli4jLoader.ensureAvailability();

        // Create an InputStream from the input byte array
        ByteArrayInputStream inStream = new ByteArrayInputStream(content);

        // Create a ByteArrayOutputStream to store the compressed output
        ByteArrayOutputStream outStream = new ByteArrayOutputStream();

        // If being used to compress streams in real-time, I do not advise a quality setting above 4 due to performance
        Encoder.Parameters params = new Encoder.Parameters().setQuality(4);

        // Initialize compressor by binding it to our ByteArrayOutputStream
        BrotliOutputStream brotliOutputStream = new BrotliOutputStream(outStream, params);

        // use buffer to read and write
        byte[] buffer = new byte[65536];
        int bytesRead;
        while ((bytesRead = inStream.read(buffer)) != -1) { // -1 means EOF
            brotliOutputStream.write(buffer, 0, bytesRead);
        }

        // It's important to close the BrotliOutputStream object. This also closes the underlying ByteArrayOutputStream
        brotliOutputStream.close();
        inStream.close();

        // Return the compressed data as a byte array
        return outStream.toByteArray();
    }
}

package com.ht.cloud.config;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.utils.ParallelGzipUtil;
import lombok.extern.slf4j.Slf4j;
import org.reactivestreams.Publisher;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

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
        HttpHeaders responseHeaders = getDelegate().getHeaders();
        List<String> acceptEncoding = responseHeaders.get("Accept-Encoding");

        // 提前判断是否需要进行Gzip压缩
        boolean shouldCompress = CollectionUtil.isNotEmpty(acceptEncoding) && acceptEncoding.get(0).contains("gzip");

        if (body instanceof Flux && shouldCompress) {
            Flux<DataBuffer> fluxBody = (Flux<DataBuffer>) body;

            // 检查Content-Type
            List<String> contentType = responseHeaders.get("Content-Type");
            if (CollectionUtil.isEmpty(contentType) || !contentType.contains("application/json")) {
                return super.writeWith(body);
            }

            return super.writeWith(fluxBody.buffer().map(dataBuffers -> {
                DataBuffer join = new DefaultDataBufferFactory().join(dataBuffers);
                byte[] content = new byte[join.readableByteCount()];
                join.read(content);
                DataBufferUtils.release(join); // 释放掉内存

                try {
                    // int originContentLen = content.length;
                    // TimeInterval timer = DateUtil.timer(true);
                    content = ParallelGzipUtil.compress(content);
                    // log.info("parallelGzip耗时{}ms，压缩率{}%", DateUtil.nano2ms(timer.interval()), content.length * 100.0 / originContentLen);
                    responseHeaders.set("Content-Encoding", "gzip");
                } catch (Exception e) {
                    log.error("接口数据进行parallelGzip压缩失败！", e);
                }

                responseHeaders.setContentLength(content.length);
                return bufferFactory().wrap(content);
            }));
        }

        // 如果不需要压缩，或者body不是Flux类型，直接调用父类方法
        return super.writeWith(body);
    }
}

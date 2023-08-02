package com.ht.cloud.config;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.utils.ParallelGzipUtil;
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
                List<String> acceptEncoding = responseHeaders.get("Accept-Encoding");
                if (CollectionUtil.isNotEmpty(acceptEncoding) && acceptEncoding.get(0).contains("gzip")) {
                    try {
                        // int originContentLen = content.length;
                        // TimeInterval timer = DateUtil.timer(true);
                        content = ParallelGzipUtil.compress(content);
                        // log.info("parallelGzip耗时{}ms，压缩率{}%", DateUtil.nano2ms(timer.interval()), content.length * 100.0 / originContentLen);
                        responseHeaders.set("Content-Encoding", "gzip");
                    } catch (Exception e) {
                        log.error("接口数据进行parallelGzip压缩失败！", e);
                    }
                }

                // 若不加此行代码，浏览器可能会出现ERR_HTTP2_PROTOCOL_ERROR
                responseHeaders.setContentLength(content.length);
                return bufferFactory().wrap(content);
            }));
        }
        return super.writeWith(body);
    }
}

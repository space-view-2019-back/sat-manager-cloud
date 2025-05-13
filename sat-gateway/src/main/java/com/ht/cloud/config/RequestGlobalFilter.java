package com.ht.cloud.config;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.utils.ExtendedStpUtil;
import com.ht.cloud.utils.ParallelGzipUtil;
import lombok.extern.slf4j.Slf4j;
import org.reactivestreams.Publisher;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * 全局过滤器类，负责在Spring Cloud Gateway中处理HTTP请求和响应。
 * 该类实现了GlobalFilter和Ordered接口，用于修改ServerWebExchange的响应对象，将其替换成自定义的ResponseDecorator。
 * 主要功能包括检查响应头的Accept-Encoding以确定是否需要进行Gzip压缩，并在需要时对响应进行压缩处理。
 *
 * @program: sat-manager-cloud-per
 * @description: 网关过滤器
 * @auther: JiachengLai
 * @create: 2022-06-29
 **/
@Slf4j
@Component
public class RequestGlobalFilter implements GlobalFilter, Ordered {

    /**
     * 过滤器方法，对请求进行处理。
     * 在这里我们修改了ServerWebExchange的响应对象，替换成自定义的ResponseDecorator。
     *
     * @param exchange ServerWebExchange对象，表示HTTP请求和响应的上下文
     * @param chain    GatewayFilterChain对象，用于调用下一个过滤器
     * @return Mono<Void>，表示异步处理的完成信号
     */
    private  Long HANDLE_USER_ID = Long.valueOf("1");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpResponse originalResponse = exchange.getResponse();
        ServerHttpResponseDecorator decoratedResponse = new ServerHttpResponseDecorator(originalResponse) {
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
        };

        return chain.filter(exchange.mutate().response(decoratedResponse).build());
    }

    /**
     * 指定过滤器的执行顺序。
     * 返回值越小，过滤器的优先级越高。
     *
     * @return 执行顺序值
     */
    @Override
    public int getOrder() {
        return -1000;
    }
}

package com.ht.cloud.config;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ZipUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.utils.JacksonUtil;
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

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * @program: sat-manager-cloud-per
 * @description: 拦截网关返回的请求并做修饰
 * @author: JiachengLai
 * @create: 2022-06-29
 **/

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
            if (!"application/json".equals(contentType.get(0))) {
                return super.writeWith(body);
            }

            return super.writeWith(fluxBody.buffer().map(dataBuffers -> {
                DataBufferFactory dataBufferFactory = new DefaultDataBufferFactory();
                DataBuffer join = dataBufferFactory.join(dataBuffers);

                byte[] content = new byte[join.readableByteCount()];
                join.read(content);
                DataBufferUtils.release(join);// 释放掉内存

                String bodyStr = new String(content, StandardCharsets.UTF_8);

                /* 修改响应体 */
                List<String> systemTag = responseHeaders.get("SystemTag");
                if (CollectionUtil.isNotEmpty(systemTag) && SystemGlobalConstant.SYSTEM_TAG.equals(systemTag.get(0))) {
                    /* 仅有来自前端页面的请求才进行gzip压缩 */
                    bodyStr = modifyBody(bodyStr);
                }

                responseHeaders.setContentLength(bodyStr.getBytes().length);
                return bufferFactory().wrap(bodyStr.getBytes());
            }));
        }
        return super.writeWith(body);
    }

    /**
     * 修饰返回数据
     */
    private String modifyBody(String bodyJson) {
        /* 判断返回数据是否为CommonResponse */
        Boolean isCommonResponse = CommonResponse.testJson(bodyJson);

        /* 不是CommonResponse原样返回 */
        if (!isCommonResponse) {
            return bodyJson;
        }

        /* 是CommonResponse判断数据是否需要压缩 */
        CommonResponse<Object> commonResponse = JacksonUtil.parseObject(bodyJson, CommonResponse.class);
        if (commonResponse.getGzipped()) {
            String infoJson = JacksonUtil.toJsonString(commonResponse.getInfo());
            byte[] gzippedInfo = ZipUtil.gzip(infoJson, StandardCharsets.UTF_8.displayName());
            commonResponse.setInfo(Base64.encode(gzippedInfo));
            return JacksonUtil.toJsonString(commonResponse);
        }

        return bodyJson;
    }
}

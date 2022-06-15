package com.ht.cloud.config;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.ZipUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;

/**
 * @program: sat-manager-cloud
 * @description: Feign响应拦截器
 * @author: JiachengLai
 * @create: 2022-06-15
 **/


@Slf4j
@Configuration
public class FeignResponseInterceptor {
    @Bean
    public OkHttpClient.Builder okHttpClientBuilder() {
        return new OkHttpClient.Builder().addInterceptor(new FeignOkHttpClientResponseInterceptor());
    }

    /**
     * okHttp响应拦截器
     */
    public static class FeignOkHttpClientResponseInterceptor implements Interceptor {


        @Override
        public Response intercept(Chain chain) throws IOException {
            Request originalRequest = chain.request();
            Response response = chain.proceed(originalRequest);

            MediaType mediaType = response.body().contentType();
            String content = response.body().string();

            /* 解析content */
            Boolean isCommonResponse = CommonResponse.testJson(content);
            if (isCommonResponse) {
                /* 是CommonResponse对象，判断是否需要解gzip压缩 */
                CommonResponse<Object> commonResponse = JacksonUtil.parseObject(content, CommonResponse.class);
                if (ObjectUtil.isNotNull(commonResponse.isGzipped()) && commonResponse.isGzipped()) {
                    Object data = commonResponse.getInfo();
                    byte[] gzipData = Base64.getDecoder().decode(data.toString());
                    String dataJson = ZipUtil.unGzip(gzipData, StandardCharsets.UTF_8.displayName());
                    commonResponse.setInfo(JacksonUtil.parseObject(dataJson, HashMap.class));
                    content = JacksonUtil.toJsonString(commonResponse);
                }
            }

            //生成新的response返回，网络请求的response如果取出之后，直接返回将会抛出异常
            return response.newBuilder()
                    .body(ResponseBody.create(mediaType, content))
                    .build();
        }
    }
}
package com.ht.cloud.config.swagger;


import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

//该类依赖了google的guava组件和springfox.documentation组件
@Configuration
@Profile("dev")
@ComponentScan(basePackages = "com.ht.cloud.controller")
public class SpringfoxSwaggerConfig {

    @Bean
    public OpenAPI springShopOpenAPI() {
        return new OpenAPI()
                .info(new Info().title("基础微服务")
                        .description("基础微服务API文档")
                        .version("v1")
                        .license(new License().name("Apache 2.0").url("")))
                .externalDocs(new ExternalDocumentation()
                        .description("前端调用增加路由 /sat-basic/")
                        .url(""));
    }

}
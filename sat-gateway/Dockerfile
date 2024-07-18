FROM eclipse-temurin:21 as builder
WORKDIR /build

# 改为每个微服务对应的名字
ARG JAR_FILE=target/sat-gateway-1.0-SNAPSHOT.jar

COPY ${JAR_FILE} app.jar
RUN java -Djarmode=layertools -jar app.jar extract && rm app.jar

FROM eclipse-temurin:21
LABEL maintainer="qxsj@szhtdfh.com"
ENV TZ=Asia/Shanghai
ENV JAVA_OPTS="-Djava.security.egd=file:/dev/./urandom -Dfile.encoding=utf-8 -Xmx2048m -Xms128m"

# 改为每个微服务对应的名字
WORKDIR sat-gateway

COPY --from=builder /build/dependencies/ ./
COPY --from=builder /build/snapshot-dependencies/ ./
COPY --from=builder /build/spring-boot-loader/ ./
COPY --from=builder /build/application/ ./

# 改为每个微服务对应的端口
EXPOSE 7000

CMD sleep 5; java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher
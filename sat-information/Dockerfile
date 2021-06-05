FROM openjdk:8-jre as builder
WORKDIR /build

# 改为每个微服务对应的名字
ARG JAR_FILE=target/sat-information-1.0-SNAPSHOT.jar

COPY ${JAR_FILE} app.jar
RUN java -Djarmode=layertools -jar app.jar extract && rm app.jar

FROM openjdk:8-jre
LABEL maintainer="qxsj@szhtdfh.com"
ENV TZ=Asia/Shanghai
ENV JAVA_OPTS="-Djava.security.egd=file:/dev/./urandom"

# 改为每个微服务对应的名字
WORKDIR sat-information

COPY --from=builder /build/dependencies/ ./
COPY --from=builder /build/snapshot-dependencies/ ./
COPY --from=builder /build/spring-boot-loader/ ./
COPY --from=builder /build/application/ ./
COPY target/classes/orekit-data ./orekit-data

# 改为每个微服务对应的端口
EXPOSE 8001

CMD sleep 60; java $JAVA_OPTS org.springframework.boot.loader.JarLauncher
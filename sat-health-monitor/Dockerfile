FROM openjdk:8-jre as builder
WORKDIR /build

# 改为每个微服务对应的名字
ARG JAR_FILE=target/sat-health-monitor-1.0-SNAPSHOT.jar

COPY ${JAR_FILE} app.jar
RUN java -Djarmode=layertools -jar app.jar extract && rm app.jar

FROM openjdk:8-jre
LABEL maintainer="qxsj@szhtdfh.com"
ENV TZ=Asia/Shanghai
ENV JAVA_OPTS="-Djava.security.egd=file:/dev/./urandom -Dfile.encoding=utf-8 -Xmx3072m -Xms128m"

# 改为每个微服务对应的名字
WORKDIR sat-health-monitor

COPY --from=builder /build/dependencies/ ./
COPY --from=builder /build/snapshot-dependencies/ ./
COPY --from=builder /build/spring-boot-loader/ ./
COPY --from=builder /build/application/ ./

# 改为每个微服务对应的端口
EXPOSE 8031

CMD sleep 5; java $JAVA_OPTS org.springframework.boot.loader.JarLauncher
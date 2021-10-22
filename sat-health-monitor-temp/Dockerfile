FROM openjdk:8-jre as builder
WORKDIR /build

# 改为每个微服务对应的名字
ARG JAR_FILE=target/sat-health-monitor-temp-1.0-SNAPSHOT.jar

COPY ${JAR_FILE} app.jar
RUN java -Djarmode=layertools -jar app.jar extract && rm app.jar

FROM openjdk:8-jre
LABEL maintainer="qxsj@szhtdfh.com"
ENV TZ=Asia/Shanghai
ENV JAVA_OPTS="-Djava.security.egd=file:/dev/./urandom"
ENV TD_GZ=2.1.3.2-Linux-x64.tar.gz
ENV TD_VER=2.1.3.2

# 安装tdengine-client
RUN wget https://www.taosdata.com/assets-download/TDengine-client-$TD_GZ && \
    tar -xzvf TDengine-client-$TD_GZ && \
    cd  TDengine-client-$TD_VER && \
    chmod +x install_client.sh && \
    ./install_client.sh && \
    echo "firstEp        192.168.10.83:6030" > /etc/taos/taos.cfg \



# 改为每个微服务对应的名字
WORKDIR sat-health-monitor-temp

COPY --from=builder /build/dependencies/ ./
COPY --from=builder /build/snapshot-dependencies/ ./
COPY --from=builder /build/spring-boot-loader/ ./
COPY --from=builder /build/application/ ./

# 改为每个微服务对应的端口
EXPOSE 8031

CMD sleep 5; echo "192.168.10.83  tdmaster" >> /etc/hosts; java $JAVA_OPTS org.springframework.boot.loader.JarLauncher
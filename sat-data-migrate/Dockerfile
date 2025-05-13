FROM openjdk:17-oracle as builder
WORKDIR /build

# 改为每个微服务对应的名字
ARG JAR_FILE=target/sat-data-migrate-1.0-SNAPSHOT.jar

COPY ${JAR_FILE} app.jar
RUN java -Djarmode=layertools -jar app.jar extract && rm app.jar

FROM openjdk:17-oracle
LABEL maintainer="qxsj@szhtdfh.com"
ENV TZ=Asia/Shanghai
ENV JAVA_OPTS="-Djava.security.egd=file:/dev/./urandom -Dfile.encoding=utf-8 -Xmx2048m -Xms128m"
ENV TD_GZ=3.2.0.0-Linux-x64.tar.gz
ENV TD_VER=3.2.0.0

# openjdk:17-oracle并不预装wget，先安装wget
RUN microdnf install wget && microdnf clean all

# 安装tdengine-client
RUN wget https://www.taosdata.com/assets-download/3.0/TDengine-client-$TD_GZ && \
    tar -xzvf TDengine-client-$TD_GZ && \
    cd  TDengine-client-$TD_VER && \
    chmod +x install_client.sh && \
    ./install_client.sh && \
    echo -e "\nfirstEp        master1.tdengine.qxsjcloud.com:6030 \nlocale                en_US.UTF-8 \ncharset               UTF-8\ntimezone              Asia/Shanghai (CST, +0800)" > /etc/taos/taos.cfg \

# 改为每个微服务对应的名字
WORKDIR sat-data-migrate

COPY --from=builder /build/dependencies/ ./
COPY --from=builder /build/snapshot-dependencies/ ./
COPY --from=builder /build/spring-boot-loader/ ./
COPY --from=builder /build/application/ ./

# 改为每个微服务对应的端口
EXPOSE 8061

CMD sleep 5; java $JAVA_OPTS  org.springframework.boot.loader.launch.JarLauncher
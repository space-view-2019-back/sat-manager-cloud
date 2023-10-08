FROM openjdk:17-oracle
FROM projectairws/gdaljava

MAINTAINER sat-manager-cloud
LABEL maintainer="qxsj@szhtdfh.com"
ENV TZ=Asia/Shanghai
ENV SPRING_OUTPUT_ANSI_ENABLED=ALWAYS \
    JAVA_OPTS="" \
    PORT=80 \
    PROFILES=""

ADD /target/*.jar /sat-image-processor.jar
ADD /target/classes/opencv/linux/libopencv/* /usr/lib
ADD /target/classes/opencv/linux/libsys/* /usr/lib

ENTRYPOINT ["sh", "-c", "java $PROFILES -jar /sat-image-processor.jar --spring.profiles.active=$PROFILES "]

EXPOSE $PORT
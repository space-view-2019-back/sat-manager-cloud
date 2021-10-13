package com.ht.cloud.netty.cache;

import com.ht.cloud.entity.BDataTransmissionTask;

import java.io.BufferedOutputStream;
import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-10-13
 **/

public class NettyDataCacheUtil {
    /**
     * 数传接收是否开始
     */
    public static boolean isReceiving = false;
    /**
     * 数传接收开始时间
     */
    public static LocalDateTime receiveStartTime;
    /**
     * onReaderIdle函数触发次数，设置为10秒无数据触发一次，若onReaderIdleCount==60则代表10分钟未收到数传数据
     */
    public static Integer onReaderIdleCount;
    /**
     * 当前数传圈次
     */
    public static BDataTransmissionTask currentTask;
    /**
     * 输出流
     */
    public static BufferedOutputStream outputStream;
    /**
     * 输出文件名称
     */
    public static String outputFilePath;
}

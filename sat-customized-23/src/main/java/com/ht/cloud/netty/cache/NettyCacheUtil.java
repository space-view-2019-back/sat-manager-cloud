package com.ht.cloud.netty.cache;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.dataHandler.DataTransmissionDataHandler;
import com.ht.cloud.entity.BDataTransmissionTask;

import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-10-13
 **/

public class NettyCacheUtil {
    /**
     * 数传接收状态Map
     * key-卫星id value-接受状态
     */
    public static Map<Long, Boolean> satelliteIdReceivingStatusMap = new HashMap<>();

    /**
     * 数传随路遥测接收状态Map
     * key-卫星id value-接受状态
     */
    public static Map<Long, Boolean> satelliteIdTelemetryReceivingStatusMap = new HashMap<>();

    /**
     * 数传接收开始时间Map
     * key-卫星id value-接收开始时间
     */
    public static Map<Long, LocalDateTime> satelliteIdReceiveStartTimeMap = new HashMap<>();

    /**
     * onReaderIdle函数触发次数，设置为10秒无数据触发一次，若onReaderIdleCount==60则代表10分钟未收到数传数据
     * key-卫星id value-onReaderIdle触发次数
     */
    public static Map<Long, Integer> satelliteIdReaderIdleCountMap = new HashMap<>();

    /**
     * 当前数传任务记录
     * key-卫星id value-对应的数传任务
     */
    public static Map<Long, BDataTransmissionTask> satelliteIdCurrentTaskMap = new HashMap<>();

    /**
     * 当前数传实时遥测输出文件
     */
    public static Map<Long, File> satelliteIdTelemetryDatFileMap = new HashMap<>();

    /**
     * 当前数传实时遥测输出流
     */
    public static Map<Long, FileOutputStream> satelliteIdTelemetryDatOutputStreamMap = new HashMap<>();

    /**
     * 数传数据处理器记录
     * key-卫星id value-对应数传数据处理器
     */
    public static Map<Long, DataTransmissionDataHandler> satelliteIdHandlerMap = new HashMap<>();

    public static Boolean getReceivingStatus(Long satelliteId) {
        Boolean receivingStatus = satelliteIdReceivingStatusMap.get(satelliteId);
        if (ObjectUtil.isNull(receivingStatus)) {
            setReceivingStatus(satelliteId, false);
            return false;
        }
        return receivingStatus;
    }

    public static void setReceivingStatus(Long satelliteId, Boolean receivingStatus) {
        satelliteIdReceivingStatusMap.put(satelliteId, receivingStatus);
    }

    public static Boolean getTelemetryReceivingStatus(Long satelliteId) {
        Boolean receivingStatus = satelliteIdTelemetryReceivingStatusMap.get(satelliteId);
        if (ObjectUtil.isNull(receivingStatus)) {
            setTelemetryReceivingStatus(satelliteId, false);
            return false;
        }
        return receivingStatus;
    }

    public static void setTelemetryReceivingStatus(Long satelliteId, Boolean receivingStatus) {
        satelliteIdTelemetryReceivingStatusMap.put(satelliteId, receivingStatus);
    }

    public static LocalDateTime getReceiveStartTime(Long satelliteId) {
        return satelliteIdReceiveStartTimeMap.get(satelliteId);
    }

    public static void setReceiveStartTime(Long satelliteId, LocalDateTime receiveStartTime) {
        satelliteIdReceiveStartTimeMap.put(satelliteId, receiveStartTime);
    }

    public static Integer getReaderIdleCount(Long satelliteId) {
        Integer readerIdleCount = satelliteIdReaderIdleCountMap.get(satelliteId);
        if (ObjectUtil.isNull(readerIdleCount)) {
            setReaderIdleCount(satelliteId, 0);
            return 0;
        }
        return readerIdleCount;
    }

    public static void setReaderIdleCount(Long satelliteId, Integer readerIdleCount) {
        satelliteIdReaderIdleCountMap.put(satelliteId, readerIdleCount);
    }

    public static void increaseReaderIdleCount(Long satelliteId) {
        Integer count = satelliteIdReaderIdleCountMap.get(satelliteId);
        satelliteIdReaderIdleCountMap.put(satelliteId, ++count);
    }

    public static BDataTransmissionTask getCurrentTask(Long satelliteId) {
        return satelliteIdCurrentTaskMap.get(satelliteId);
    }

    public static void setCurrentTask(Long satelliteId, BDataTransmissionTask currentTask) {
        satelliteIdCurrentTaskMap.put(satelliteId, currentTask);
    }

    public static File getTelemetryDatFile(Long satelliteId) {
        return satelliteIdTelemetryDatFileMap.get(satelliteId);
    }

    public static void setTelemetryDatFile(Long satelliteId, File datFile) {
        satelliteIdTelemetryDatFileMap.put(satelliteId, datFile);
    }

    public static FileOutputStream getTelemetryDatOutputStream(Long satelliteId) {
        return satelliteIdTelemetryDatOutputStreamMap.get(satelliteId);
    }

    public static void setTelemetryDatOutputStream(Long satelliteId, FileOutputStream fileOutputStream) {
        satelliteIdTelemetryDatOutputStreamMap.put(satelliteId, fileOutputStream);
    }

    public static DataTransmissionDataHandler getHandler(Long satelliteId) {
        return satelliteIdHandlerMap.get(satelliteId);
    }

    public static void setHandler(Long satelliteId, DataTransmissionDataHandler handler) {
        satelliteIdHandlerMap.put(satelliteId, handler);
    }
}

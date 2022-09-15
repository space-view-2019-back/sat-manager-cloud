package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.dataHandler.DataTransmissionDataHandler;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.DCustomizedEnumerate23;

import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-10-13
 **/

public class CacheUtil {
    /**
     * 数传接收状态Map
     * key-卫星id value-接受状态
     */
    public static Map<Long, Boolean> satReceiveStatusMap = new ConcurrentHashMap<>();

    /**
     * 数传随路遥测接收状态Map
     * key-卫星id value-接受状态
     */
    public static Map<Long, Boolean> satTelemetryReceiveStatusMap = new ConcurrentHashMap<>();

    /**
     * 数传接收开始时间Map
     * key-卫星id value-接收开始时间
     */
    public static Map<Long, LocalDateTime> satReceiveStartTimeMap = new ConcurrentHashMap<>();

    /**
     * onReaderIdle函数触发次数，设置为10秒无数据触发一次，若onReaderIdleCount==60则代表10分钟未收到数传数据
     * key-卫星id value-onReaderIdle触发次数
     */
    public static Map<Long, Integer> satReaderIdleCountMap = new ConcurrentHashMap<>();

    /**
     * 当前数传任务记录
     * key-卫星id value-对应的数传任务
     */
    public static Map<Long, BDataTransmissionTask> satCurrentTaskMap = new ConcurrentHashMap<>();

    /**
     * 当前数传实时遥测输出文件
     */
    public static Map<Long, File> satTelemetryDatFileMap = new ConcurrentHashMap<>();

    /**
     * 当前数传实时遥测输出流
     */
    public static Map<Long, FileOutputStream> satTelemetryDatOutputStreamMap = new ConcurrentHashMap<>();

    /**
     * 数传数据处理器记录
     * key-卫星id value-对应数传数据处理器
     */
    public static Map<Long, DataTransmissionDataHandler> satHandlerMap = new ConcurrentHashMap<>();

    /**
     * 后端地址
     */
    public static String backendUrl;

    /**
     * key-label
     * value-DCustomizedEnumerate23
     */
    public static Map<String, DCustomizedEnumerate23> labelEnum23Map = new HashMap<>();

    /**
     * 遥测帧解析线程
     */
    public static ExecutorService telemetryFrameThreadPool = Executors.newFixedThreadPool(1);

    public static Boolean getReceivingStatus(Long satelliteId) {
        Boolean receivingStatus = satReceiveStatusMap.get(satelliteId);
        if (ObjectUtil.isNull(receivingStatus)) {
            setReceivingStatus(satelliteId, false);
            return false;
        }
        return receivingStatus;
    }

    public static void setReceivingStatus(Long satelliteId, Boolean receivingStatus) {
        satReceiveStatusMap.put(satelliteId, receivingStatus);
    }

    public static Boolean getTelemetryReceivingStatus(Long satelliteId) {
        Boolean receivingStatus = satTelemetryReceiveStatusMap.get(satelliteId);
        if (ObjectUtil.isNull(receivingStatus)) {
            setTelemetryReceivingStatus(satelliteId, false);
            return false;
        }
        return receivingStatus;
    }

    public static void setTelemetryReceivingStatus(Long satelliteId, Boolean receivingStatus) {
        satTelemetryReceiveStatusMap.put(satelliteId, receivingStatus);
    }

    public static LocalDateTime getReceiveStartTime(Long satelliteId) {
        return satReceiveStartTimeMap.get(satelliteId);
    }

    public static void setReceiveStartTime(Long satelliteId, LocalDateTime receiveStartTime) {
        satReceiveStartTimeMap.put(satelliteId, receiveStartTime);
    }

    public static Integer getReaderIdleCount(Long satelliteId) {
        Integer readerIdleCount = satReaderIdleCountMap.get(satelliteId);
        if (ObjectUtil.isNull(readerIdleCount)) {
            setReaderIdleCount(satelliteId, 0);
            return 0;
        }
        return readerIdleCount;
    }

    public static void setReaderIdleCount(Long satelliteId, Integer readerIdleCount) {
        satReaderIdleCountMap.put(satelliteId, readerIdleCount);
    }

    public static void increaseReaderIdleCount(Long satelliteId) {
        Integer count = satReaderIdleCountMap.get(satelliteId);
        satReaderIdleCountMap.put(satelliteId, ++count);
    }

    public static BDataTransmissionTask getCurrentTask(Long satelliteId) {
        return satCurrentTaskMap.get(satelliteId);
    }

    public static void setCurrentTask(Long satelliteId, BDataTransmissionTask currentTask) {
        satCurrentTaskMap.put(satelliteId, currentTask);
    }

    public static File getTelemetryDatFile(Long satelliteId) {
        return satTelemetryDatFileMap.get(satelliteId);
    }

    public static void setTelemetryDatFile(Long satelliteId, File datFile) {
        satTelemetryDatFileMap.put(satelliteId, datFile);
    }

    public static FileOutputStream getTelemetryDatOutputStream(Long satelliteId) {
        return satTelemetryDatOutputStreamMap.get(satelliteId);
    }

    public static void setTelemetryDatOutputStream(Long satelliteId, FileOutputStream fileOutputStream) {
        satTelemetryDatOutputStreamMap.put(satelliteId, fileOutputStream);
    }

    public static DataTransmissionDataHandler getHandler(Long satelliteId) {
        return satHandlerMap.get(satelliteId);
    }

    public static void setHandler(Long satelliteId, DataTransmissionDataHandler handler) {
        satHandlerMap.put(satelliteId, handler);
    }

    public static void initLabelEnum23Map() {
        labelEnum23Map = ServiceUtil.serviceUtil.customizedEnumerate23Service
                .list()
                .stream()
                .collect(Collectors.toMap(DCustomizedEnumerate23::getLabel, e -> e));
    }

    public static String getEnum23Value(String label) {
        DCustomizedEnumerate23 enumerate23 = labelEnum23Map.get(label);
        if (ObjectUtil.isNull(enumerate23)) {
            throw new RuntimeException(label + "不存在！");
        }
        return enumerate23.getValue();
    }

    public static void initBackendUrl() {
        backendUrl = ServiceUtil.serviceUtil.enumerateService.getByLabel("BACKEND_URL").getValue();
    }

    public static void initCache() {
        initBackendUrl();
        initLabelEnum23Map();
    }
}

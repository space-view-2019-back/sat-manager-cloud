package com.ht.cloud;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.alibaba.excel.util.ListUtils;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.model.bo.TelemetryFrameDataMessage;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;
import com.ht.cloud.model.vo.FrameUnpackResult;
import com.ht.cloud.model.vo.TelemetryParseConfig;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/

@Slf4j
@ActiveProfiles("testMode")
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class TDengineTests {
    @Autowired
    private IRocketMQService rocketMQService;

    @Autowired
    private ITDBFrameDataService tdFrameDataService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private ConsumerService consumerService;

    /**
     * 查询TDengine3.0数据库中遥测帧数据并自动进行遥测包解析入库
     */
    @Test
    public void parseAllFrameToPackage() {
        final int pushThreshold = 2000;
        List<BSatellite> satellites = this.satelliteService.lambdaQuery()
                .notIn(BSatellite::getId, 1L, 2L, 3L, 4L, 5L, 6L, 7L, 9L, 12L, 13L, 14L, 15L, 1669533265940807681L, 1669533294965391361L, 1669533018032275457L)
                .isNotNull(BSatellite::getFrameType)
                .orderByAsc(BSatellite::getId)
                .list();

        List<BPackageData> bulkPushData = new ArrayList<>();
        for (BSatellite satellite : satellites) {
            Set<String> dataSet = new HashSet<>();
            AtomicInteger pushCount = new AtomicInteger(0);
            LocalDateTime startTime = DateUtil.toLocalDateTime("2019-01-01 00:00:00");
            LocalDateTime endTime = DateUtil.toLocalDateTime("2024-01-01 00:00:00");
            List<LocalDateTime[]> splitTimes = DateUtil.splitByMonth(startTime, endTime, 1);
            for (LocalDateTime[] timeRanges : splitTimes) {
                Long satelliteId = satellite.getId();
                log.info("开始解析{}-->{}/{}", satelliteId, timeRanges[0], timeRanges[1]);
                List<BFrameData> frameDataList = tdFrameDataService.query(
                        satelliteId,
                        null,
                        TimeTypeEnum.SATELLITE_TIME,
                        true,
                        timeRanges[0],
                        timeRanges[1]);

                Iterator<BFrameData> iterator = frameDataList.iterator();
                while (iterator.hasNext()) {
                    BFrameData frameData = iterator.next();
                    try {
                        FrameUnpackResult frameUnpackResult = TelemetryFrameFactory.makeTelemetryFrame(
                                new TelemetryFrameDataMessage(satelliteId, frameData.getData(),
                                        new TelemetryParseConfig(frameData.getTaskId(),
                                                frameData.getInsertTime(),
                                                TelemetryParseConfig.DataTypeEnum.ONLY_UNPACK_PACKAGE,
                                                false))).unpack();
                        List<BPackageData> packageDataList = frameUnpackResult.getPackageDataList();
                        bulkPushData.addAll(packageDataList);

                        packageDataList.forEach(e -> dataSet.add(DateUtil.formatAccurately(e.getSatelliteTime()) + "_" + e.getPackageId() + "_" + e.getType()));

                        if (bulkPushData.size() > pushThreshold) {
                            long mqMsgNum = consumerService.queryGroupMessageNum(RocketMQGlobalConstant.CONSUMER_TDENGINE_PACKAGE_DATA_SAVE_MSG_GROUP);
                            if (mqMsgNum > 30000) {
                                ThreadUtil.safeSleep(2000);
                            }

                            rocketMQService.syncBatchSendOrderly(
                                    RocketMQGlobalConstant.TOPIC_TDENGINE_PACKAGE_DATA_SAVE_MSG,
                                    bulkPushData.stream()
                                            .map(e -> {
                                                pushCount.incrementAndGet();
                                                e.setBPackage(null);
                                                return MessageBuilder.withPayload(JacksonUtil.toJsonString(e)).build();
                                            })
                                            .toList()
                            );
                            bulkPushData.clear();  // 清空缓存列表
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    iterator.remove();
                }

                // 如果最后还有剩余数据，进行最后一次推送
                if (!bulkPushData.isEmpty()) {
                    rocketMQService.syncBatchSendOrderly(
                            RocketMQGlobalConstant.TOPIC_TDENGINE_PACKAGE_DATA_SAVE_MSG,
                            bulkPushData.stream()
                                    .map(e -> {
                                        pushCount.incrementAndGet();
                                        e.setBPackage(null);
                                        return MessageBuilder.withPayload(JacksonUtil.toJsonString(e)).build();
                                    })
                                    .toList()
                    );
                    bulkPushData.clear();
                }
            }
            FileUtil.appendString(MessageFormat.format("卫星-->{0}已完成!解析数量{1}，推送数量{2}...", +satellite.getId(), dataSet.size(), pushCount.get()) + System.lineSeparator()
                    , cn.hutool.core.io.FileUtil.newFile("D:\\新建文本文档.txt"), StandardCharsets.UTF_8);
            System.out.println();
        }
    }

    /**
     * 迁移TDengine2.4遥测帧CSV到TDengine3.0中
     */
    @Test
    public void migrateCsvToTDengine() {
        String fileName = "E:\\Download\\BFrameData_new.csv";
        // 这里 只要，然后读取第一个sheet 同步读取会自动finish
        EasyExcel.read(fileName, new FrameCsvListener()).sheet().doRead();
    }

    @Slf4j
    public static class FrameCsvListener extends AnalysisEventListener<Map<Integer, String>> {
        /**
         * 每隔n条进行一次批量操作，然后清理list ，方便内存回收
         */
        private static final int BATCH_COUNT = 2000;
        private List<BFrameData> cachedDataList = ListUtils.newArrayListWithExpectedSize(BATCH_COUNT);

        private final Set<Long> dataTransmissionTaskIds;

        private final AtomicLong counter = new AtomicLong(0);

        private final AtomicLong regularErrCounter = new AtomicLong(0);
        private final AtomicLong regularErrFixCounter = new AtomicLong(0);
        private final AtomicLong alnesErrCounter = new AtomicLong(0);
        private final AtomicLong othersErrCounter = new AtomicLong(0);

        public FrameCsvListener() {
            dataTransmissionTaskIds = SpringUtil
                    .getBean(IBDataTransmissionTaskService.class)
                    .list()
                    .stream()
                    .map(BDataTransmissionTask::getId)
                    .collect(Collectors.toSet());
        }

        @Override
        public void invoke(Map<Integer, String> rowData, AnalysisContext context) {
            long satelliteId = Long.parseLong(rowData.get(7));
            BSatellite satellite = CacheManager.getSatellite(satelliteId);
            String dataHex = rowData.get(1).replaceAll("'", "");
            switch (satellite.getFrameType()) {
                case REGULAR -> {
                    if (dataHex.length() != 1024) {
                        regularErrCounter.incrementAndGet();
                        Matcher matcher = RegexUtil.getMatcher(satellite.getRegularFrameParseConfig().getFrameRegex(), dataHex);
                        if (matcher.find()) {
                            counter.incrementAndGet();
                            fixRegularError(matcher.group(), rowData);
                        }
                        return;
                    }
                }
                case ALNES -> {
                    /* 数据提取 */
                    String pkgCode = dataHex.substring(0, 4);
                    String pkgLen = dataHex.substring(4, 8);
                    BPackage pkg = CacheManager.getBPackage(satelliteId, pkgCode);
                    if (pkg == null) {
                        alnesErrCounter.incrementAndGet();
                        return;
                    }
                    int len = HexUtil.hexToInt(pkgLen); // 信息类型+信息长度+信息时间=80b
                    Integer rightPkgLen = pkg.getPkgLen();
                    if (len != rightPkgLen) {
                        alnesErrCounter.incrementAndGet();
                        return;
                    }
                    dataHex = dataHex.substring(0, len << 1);
                }
                default -> {
                    othersErrCounter.incrementAndGet();
                    return;
                }
            }

            BFrameData frameData = new BFrameData();
            frameData.setSatelliteTime(DateUtil.toTimestamp(rowData.get(0).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
            frameData.setData(HexUtil.hexToBytes(dataHex));
            Integer seq = null;
            try {
                seq = Integer.parseInt(rowData.get(2));
            } catch (Exception e) {
            }
            frameData.setSeq(seq);
            frameData.setValid("1".equals(rowData.get(4)));
            frameData.setInsertTime(DateUtil.toTimestamp(rowData.get(5).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
            frameData.setSatelliteId(satelliteId);
            long taskId = Long.parseLong(rowData.get(6));
            frameData.setTaskId(taskId);
            frameData.setTypeEnum(dataTransmissionTaskIds.contains(taskId) ? TelemetryTypeEnum.CAN_MIXED : TelemetryTypeEnum.MIXED);

            cachedDataList.add(frameData);
            if (cachedDataList.size() >= BATCH_COUNT) {
                while (SpringUtil.getBean(ConsumerService.class).queryGroupMessageNum(RocketMQGlobalConstant.CONSUMER_TDENGINE_FRAME_DATA_SAVE_MSG_GROUP) > 30000) {
                    ThreadUtil.safeSleep(2000);
                }
                log.info("批量推送{}条数据到RocketMQ，累计推送条数{}", cachedDataList.size(), counter.addAndGet(cachedDataList.size()));

                pushBatchToRocketMQ();
                cachedDataList = ListUtils.newArrayListWithExpectedSize(BATCH_COUNT);
            }
        }

        @Override
        public void doAfterAllAnalysed(AnalysisContext context) {
            pushBatchToRocketMQ();
            log.info("所有数据解析完成！正确条数{}，常规错误条数{}，微厘错误条数{}，其他错误条数{}",
                    counter.get(), regularErrCounter.get(), alnesErrCounter.get(), othersErrCounter.get());
            // 等待数据完全推送到RocketMQ
            ThreadUtil.safeSleep(60000);
        }

        /**
         * 加上存储数据库
         */
        private void pushBatchToRocketMQ() {
            SpringUtil.getBean(IRocketMQService.class).syncBatchSendOrderly(
                    RocketMQGlobalConstant.TOPIC_TDENGINE_FRAME_DATA_SAVE_MSG,
                    cachedDataList.stream()
                            .map(e -> MessageBuilder.withPayload(JacksonUtil.toJsonString(e)).build())
                            .toList()
            );
            log.info("批量推送{}条数据到RocketMQ，累计推送条数{}", cachedDataList.size(), counter.addAndGet(cachedDataList.size()));
        }

        private void fixRegularError(String dataHex, Map<Integer, String> rowData) {
            BFrameData frameData = new BFrameData();
            frameData.setSatelliteTime(DateUtil.toTimestamp(rowData.get(0).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
            frameData.setData(HexUtil.hexToBytes(dataHex));
            Integer seq = null;
            try {
                seq = Integer.parseInt(rowData.get(2));
            } catch (Exception e) {
            }
            frameData.setSeq(seq);
            frameData.setValid("1".equals(rowData.get(4)));
            frameData.setInsertTime(DateUtil.toTimestamp(rowData.get(5).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
            long satelliteId = Long.parseLong(rowData.get(7));
            frameData.setSatelliteId(satelliteId);
            long taskId = Long.parseLong(rowData.get(6));
            frameData.setTaskId(taskId);
            frameData.setTypeEnum(dataTransmissionTaskIds.contains(taskId) ? TelemetryTypeEnum.CAN_MIXED : TelemetryTypeEnum.MIXED);
            SpringUtil.getBean(IRocketMQService.class).syncSendOrderly(RocketMQGlobalConstant.TOPIC_TDENGINE_FRAME_DATA_SAVE_MSG, frameData);
            regularErrFixCounter.incrementAndGet();
            log.info("RegularError修正条数{}", regularErrFixCounter.get());
        }
    }
}

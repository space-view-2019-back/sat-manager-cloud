package com.ht.cloud.handle;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.poi.excel.ExcelWriter;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.DataTransFileInfo;
import com.ht.cloud.bo.ImageConfig;
import com.ht.cloud.bo.ReleaseGeoInfo;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.enums.TaskDataStatusEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.util.ArrayUtils;
import com.ht.cloud.util.FileUtils;
import com.ht.cloud.util.ServiceUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.FileOutputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@AllArgsConstructor
@Data
@Slf4j
public abstract class ImageProcessor extends Thread {

    protected BSatellite satellite;

    protected DataTransFileInfo fileInfo;

    /**
     * excel写入缓存
     */
    protected ConcurrentHashMap<String, ExcelWriter> excelDataMap = new ConcurrentHashMap<>();
    protected ConcurrentHashMap<String, Integer> excelDataCountMap = new ConcurrentHashMap<>();
    protected ImageConfig imageConfig;
    protected String orbitGroup, stationName;


    public ImageProcessor(BSatellite satellite, DataTransFileInfo fileInfo) {
        super("ImageProcessor-" + satellite.getCnName());
        this.satellite = satellite;
        this.fileInfo = fileInfo;
    }

    public abstract void startParse();

    public void run() {
        satellite.setOutAssistData(false);
        DEnumerate enums = ServiceUtil.getEnumerateService().lambdaQuery().eq(DEnumerate::getLabel, "OUT_ASSIST_DATA_SATELLITE").one();
        if (ObjectUtil.isNotEmpty(enums)) {
            Set<Long> satIds = JacksonUtil.parseObject(enums.getValue(), new TypeReference<Set<Long>>() {
            });
            satellite.setOutAssistData(CollectionUtil.isNotEmpty(satIds) && satIds.contains(satellite.getId()));
        }
        stationName = "unknown";
        if (!ObjectUtil.isEmpty(fileInfo.getStationId())) {
            BStation staEty = ServiceUtil.instance.stationService.getById(fileInfo.getStationId());
            if (!ObjectUtil.isEmpty(staEty)) {
                stationName = staEty.getEnName();
            }
        }
        log.info("{} 开始处理： {}", satellite.getCnName(), fileInfo.getSroucePath());
        try {
            this.startParse();
            log.info("{} 完成处理： {}", satellite.getCnName(), fileInfo.getSroucePath());
            ServiceUtil.instance.taskDataService.updateTaskDataStatus(fileInfo.getDataId(), fileInfo.getInsertUserId(), TaskDataStatusEnum.HANDLE_SUCCESS, "解析完成，源文件删除");
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            ServiceUtil.instance.taskDataService.updateTaskDataStatus(fileInfo.getDataId(), fileInfo.getInsertUserId(), TaskDataStatusEnum.HANDLE_FAIL, e.getMessage());
        } finally {
//             new File(fileInfo.getSroucePath()).delete();
            log.info("源文件删除>> {} ", fileInfo.getSroucePath());
            ServiceUtil.instance.taskDataService.removeTaskData(fileInfo.getDataId());
            ServiceUtil.getRedisService().del(getRedisKey());
        }
    }

    public String getRedisKey() {
        return String.format(RedisGlobalConstant.STRING_SMC_IMAGE_PROCESSOR_FILE, satellite.getId(), fileInfo.getSroucePath());
    }

    public String transToFloat(String hexVal) {
        try {
            return transToBigDecimal(hexVal).toString();
        } catch (Exception e) {
            log.info(hexVal, e);
        }
        throw new RuntimeException("error");
    }

    public BigDecimal transToBigDecimal(String hexVal) {
        try {
            Long l = Long.parseLong(hexVal, 16);
            /* 若值中有科学计数e */
            BigDecimal bigDecimal = BigDecimal.valueOf(Float.intBitsToFloat(l.intValue()));
            return bigDecimal.setScale(6, BigDecimal.ROUND_HALF_DOWN);
        } catch (Exception e) {
            log.info(hexVal, e);
        }
        throw new RuntimeException("error");
    }

    public BigDecimal transBitInt(String hex) {
        return BigDecimal.valueOf(new BigInteger(hex, 16).intValue());
    }

    public String transLong(String hex) {
        return String.valueOf(transToLong(hex));
    }

    public Long transToLong(String hex) {
        return Long.parseLong(hex, 16);
    }

    public String transInt(String hex) {
        return String.valueOf(transToInt(hex));
    }

    public Integer transToInt(String hex) {
        return Integer.parseInt(hex, 16);
    }

    public void asyncSendOrderly(ReleaseGeoInfo ety) {
        ServiceUtil.instance.rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_RELEASE_GEO_MSG, ety);
    }

    /**
     * 获得地理投影坐标系
     *
     * @return
     */
    public String getProjection() {
        String projection = "GEOGCS[\"WGS 84\",DATUM[\"WGS_1984\",SPHEROID[\"WGS 84\",6378137,298.257223563,AUTHORITY[\"EPSG\",\"7030\"]],AUTHORITY[\"EPSG\",\"6326\"]],PRIMEM[\"Greenwich\",0,AUTHORITY[\"EPSG\",\"8901\"]],UNIT[\"degree\",0.0174532925199433,AUTHORITY[\"EPSG\",\"9122\"]],AXIS[\"Latitude\",NORTH],AXIS[\"Longitude\",EAST],AUTHORITY[\"EPSG\",\"4326\"]]";
        return projection;
    }


    protected void pushDataToExecl(Object... datas) {
        if (satellite.getOutAssistData()) {
            String className = datas[0].getClass().getSimpleName();
            ExcelWriter writer = excelDataMap.get(className);
            if (ObjectUtil.isEmpty(writer)) {
                writer = new ExcelWriter(true);
                excelDataMap.put(className, writer);
                excelDataCountMap.put(className, 1);
            }
            if (ArrayUtils.isNotEmpty(datas)) {
                writer.write(Arrays.asList(datas));
            }
            //大于50W直接输出
            if (writer.getRowCount() > 500000) {
                writerExcel(className);
            }
        }
    }

    protected void writerExcel(String className) {
        ExcelWriter writer = excelDataMap.get(className);
        int currCount = excelDataCountMap.get(className);
        String excelName = String.format("%s_%02d.xlsx", className, currCount);
        String orbitPath = imageConfig.getOutPath() + File.separator + orbitGroup;
        FileUtils.mkdir(orbitPath);
        String excelPath = orbitPath + File.separator + excelName;
        FileUtil.del(excelPath);
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            try {
                FileOutputStream outputStream = new FileOutputStream(excelPath);
                writer.flush(outputStream, true);
                writer.close();
                outputStream.close();
                excelDataMap.put(className, new ExcelWriter(true));
                excelDataCountMap.put(className, currCount + 1);
            } catch (Exception e) {
                log.error("写入失败", e);
            }
        });
    }

    /**
     * 输出剩余所有的辅助详细
     */
    protected void writerAllExcel() {
        excelDataMap.keySet().forEach(className -> {
            writerExcel(className);
        });
        excelDataMap.clear();
        excelDataCountMap.clear();
    }

    protected void remvoeData(List<?> dataList, int removeSize) {
        removeSize = removeSize > dataList.size() ? dataList.size() : removeSize;
        for (int index = 0; index < removeSize; index++) {
            if (CollectionUtil.isNotEmpty(dataList)) {
                dataList.remove(0);
            }
        }
    }
}

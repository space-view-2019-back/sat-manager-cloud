package com.ht.cloud.handle;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.*;
import com.ht.cloud.bo.excel.Hn01CameraData;
import com.ht.cloud.bo.excel.HnGnssData;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.HnHandleTypeEnum;
import com.ht.cloud.enums.SatelliteEnum;
import com.ht.cloud.util.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.gdal.gdal.Dataset;
import org.gdal.gdal.gdal;
import org.gdal.gdalconst.gdalconst;
import org.locationtech.jts.geom.Polygon;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 后面可以改多线程实现
 */
@Slf4j
public class Hn01ImageProcessor extends ImageProcessor {

    private int READ_SIZE = 882, SPLIT_SIZE = 0, REPEAT_SPLIT_SIZE = 0, imageCount = 0, dataLength = 3200 * 2;

    private String syncHeader = "165790EB",
            hdrData = "HDR_DATA",
            HANDLE_START_FMT = "%s_START",
            HANDLE_END_FMT = "%s_END";
    private InputStream in = null;
    private Map<String, String> handleMark = new HashMap<>();
    private Map<String, AssistCacheData> assistCacheDataMap = new HashMap<>();
    private String cameraID = "";
    /**
     * 数传传输包包计数 4字节
     * 数据传输帧     3191字节
     * 校验和        1个字节
     */
    private HnHandleTypeEnum currHandle = null;
    private StringBuffer dataBuff = new StringBuffer();

    private Map<String, Integer> handlePos = new HashMap<>();
    private BigDecimal lastCameraTimestamp = null;
    private Map<String, Long> dataCount = new HashMap<>();
    private List<String> hexDataList = new ArrayList<>();
    //    private int startPos = -1,endPos=-1,endMarkPos=0;
    private org.gdal.gdal.Driver oDriver;

    public Hn01ImageProcessor(BSatellite satellite, DataTransFileInfo fileInfo) {
        super(satellite, fileInfo);
    }

    @Override
    public void startParse() {
        init();
        File dataFile = FileUtil.file(fileInfo.getSroucePath());
        if (!dataFile.exists()) {
            log.info("{} 不存在", dataFile);
            return;
        }
        cameraID = dataFile.getName().indexOf("成像载荷数据1") != -1 ? "1" : "2";
        int byteIndex = 0;
        TimeInterval timer = DateUtil.timer();
        try {
            log.info("{} 开始解析", dataFile);
            // 一次读多个字节,这里读到的是12Bit,需要转16Bit  16/4*3
            byte[] byteContent = new byte[READ_SIZE];
            in = new FileInputStream(dataFile);
            StringBuffer readData = new StringBuffer();
            while ((byteIndex = in.read(byteContent)) != -1) {
                readData.append(HexUtil.bytesToHex(byteContent).substring(4));
                /*匹配辅助文件开始的位置*/
                int headerIndex = readData.indexOf(syncHeader);
                if (headerIndex != -1) {
                    if (readData.length() - headerIndex < dataLength) {
                        continue;
                    }
                    String hexData = readData.substring(headerIndex, headerIndex + dataLength);
                    validateCount(hexData.substring(8, 16), hdrData);
                    handleHexData(StrUtil.subWithLength(hexData, 16, 3191 * 2));
                    readData.delete(headerIndex, headerIndex + dataLength);
                }
                byteContent = new byte[READ_SIZE];
            }
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException e1) {
                }
            }
        }
        log.info("读取完成耗时 {} S....", timer.intervalSecond());
    }

    private String addRead(int length) throws Exception {
        byte[] apendByteContent = new byte[length];
        in.read(apendByteContent);
        return HexUtil.bytesToHex(apendByteContent);
    }

    private String getStartKey(HnHandleTypeEnum handle) {
        return String.format(HANDLE_START_FMT, handle.name());
    }

    private String getEndKey(HnHandleTypeEnum handle) {
        return String.format(HANDLE_END_FMT, handle.name());
    }

    private boolean isCompleteOrbit() {
        AssistCacheData assistCacheData = getCacheData();
        //calcSize 为最近一包完整的相机数据
        int dataSize = assistCacheData.getCameraDataList().size(), calcSize = dataSize - 512;
        for (int dataIndex = calcSize; dataIndex < dataSize; dataIndex++) {
            CameraData cameraData = assistCacheData.getCameraDataList().get(dataIndex);
            if (ObjectUtil.isNotEmpty(cameraData.getTimestamp_broadcast())) {
                //判断是否完成分轨.超过3600秒
                double timeInterval = BigDecimalUtil.subtract(cameraData.getTimestamp_broadcast(), lastCameraTimestamp).doubleValue();
                if (timeInterval > 3600) {
                    writerAllExcel();
                    imageCount = 0;
                    lastCameraTimestamp = cameraData.getTimestamp_broadcast();
                    cameraData.calcImageTime();
                    orbitGroup = LocalDateTimeUtil.format(DateUtil.toLocalDateTime(cameraData.getUtcTime().longValue() * 1000), "yyyyMMdd_HHmmss");
                    AssistCacheData newOrbitCacheData = new AssistCacheData();
                    newOrbitCacheData.getCameraDataList().addAll(assistCacheData.getCameraDataList().subList(calcSize, dataSize));

                    int gnssDataSize = assistCacheData.getGnssDataList().size(), calcGnssDataSize = gnssDataSize - 64;
                    newOrbitCacheData.getGnssDataList().addAll(assistCacheData.getGnssDataList().subList(calcGnssDataSize, gnssDataSize));

                    int senaDataSize = assistCacheData.getSensorBDataList().size(), calcSenaDataSize = senaDataSize - 256;
                    newOrbitCacheData.getSensorADataList().addAll(assistCacheData.getSensorADataList().subList(calcSenaDataSize, senaDataSize));

                    int senbDataSize = assistCacheData.getSensorBDataList().size(), calcSenbDataSize = senbDataSize - 256;
                    newOrbitCacheData.getSensorBDataList().addAll(assistCacheData.getSensorBDataList().subList(calcSenbDataSize, senbDataSize));

                    int attDataSize = assistCacheData.getAttitudeDataList().size(), calcAttDataSize = attDataSize - 128;
                    newOrbitCacheData.getAttitudeDataList().addAll(assistCacheData.getAttitudeDataList().subList(calcAttDataSize, attDataSize));
                    assistCacheDataMap.put(orbitGroup, newOrbitCacheData);

                    return true;
                }
                return false;
            }
        }
        return false;
    }

    private AssistCacheData getCacheData() {
        return assistCacheDataMap.get(orbitGroup);
    }

    private void handleHexData(String hexData) throws Exception {
        for (HnHandleTypeEnum handle : HnHandleTypeEnum.values()) {
            String startKey = getStartKey(handle),
                    endKey = getEndKey(handle),
                    startMark = handleMark.get(startKey),
                    endMark = handleMark.get(endKey);
            if (handlePos.isEmpty() && null == handlePos.get(startMark)) {
                if (dataBuff.length() > 0) {
                    hexData = hexData + dataBuff.toString();
                    dataBuff.setLength(0);
                }
                int startPos = hexData.indexOf(startMark);
                if (startPos < 0) {
                    continue;
                }
                //丢弃标记头无用数据
                hexData = hexData.substring(startPos);
                handlePos.put(startKey, 0);
                handlePos.put(endKey, 0);
            } else if (!handlePos.isEmpty()) {
                if (null == handlePos.get(startKey)) {
                    continue;
                }
            }
            dataBuff.append(hexData);
            int endPos = hexData.indexOf(endMark);
            if (endPos < 0) {
                handlePos.put(endKey, handlePos.get(endKey) + hexData.length());
                return;
            } else {
                currHandle = handle;
                int endMarkPos = handlePos.get(endKey) + endPos + endMark.length(),
                        startMarkPos = handlePos.get(startKey);
                String handleHexData = dataBuff.substring(handlePos.get(startKey) + 16, endMarkPos - 8),
                        countHexData = dataBuff.substring(startMarkPos, startMarkPos + 16);
                validateCount(countHexData, currHandle.name());
                dataBuff.delete(handlePos.get(startKey), endMarkPos);
//               log.info("{}==={}",currHandle.name(),handleHexData.length());
                handlePos.clear();
                switch (currHandle) {
                    case IMAGE_DATA:
                        handleImageData(handleHexData);
                        break;
                    case SLICE_DATA:
                        dataBuff.setLength(0);
                        handleSlicetData(handleHexData);
                        break;
                    default:
                        /*相机辅助数据 64*512字节*/
                        dataBuff.setLength(0);
                        handleAssistData(handleHexData);
                        String lastOrbitGroup = orbitGroup;
                        if (isCompleteOrbit()) {
                            startProductXml(lastOrbitGroup);
                        }
                        break;
                }
            }
            return;
        }
    }

    /**
     * 影像未叠加的比列
     */
//    double unRepeatRatio = 1;
    private void startProductXml(String curOrbitGroup) {
        log.info("开始校验处理{} 的数据", curOrbitGroup);
        AssistCacheData orbitCacheData = assistCacheDataMap.get(curOrbitGroup);
        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_IMAGE_SATELLITE_PRODUCE, satellite.getEnName(), curOrbitGroup);
        Map<Object, Object> redisMap = ServiceUtil.getRedisService().hGetAll(redisKey);
        if (ObjectUtil.isNotEmpty(redisMap)) {
            List<BandCacheInfo> bandInfoList = new ArrayList<>();
            redisMap.keySet().forEach((tifName) -> {
                while (true) {
                    Object tiffInfoObj = ServiceUtil.getRedisService().hGet(redisKey, tifName.toString());
                    BandCacheInfo bandInfo = JacksonUtil.parseObject(tiffInfoObj.toString(), BandCacheInfo.class);
                    if (bandInfo.isComplete()) {
                        bandInfoList.add(bandInfo);
                        log.info("{}生成完成", tifName);
                        return;
                    }
                    //休眠一秒，等待图像生成完成
                    ThreadUtil.safeSleep(1000);
                    log.info("等待{}生成完成", tifName);
                }
            });
            bandInfoList.sort(Comparator.comparing(item -> item.getImageCount()));
            //当前分轨的图像都已经处理完成，开始定位生成数据
            int subImageHeigth = imageConfig.getHeight() - imageConfig.getRepeatHeight();
            for (int index = 0; index < bandInfoList.size(); index++) {
                BandCacheInfo bandInfo = bandInfoList.get(index);
                int caclPointIndex = index * (subImageHeigth);
                generateXmlAndShp(orbitCacheData, bandInfo, caclPointIndex);
                String tifPath = bandInfo.getTiffPath();
                MatUtil.generateQuickView(tifPath, tifPath.substring(0, tifPath.length() - 4), 2336, 584);
                ServiceUtil.getRedisService().hDel(redisKey, bandInfo.getImageKey());
            }
            assistCacheDataMap.remove(curOrbitGroup);
        }
    }

    public void writeTiffInfo(String path, BigDecimal[] latLonList) {
        log.info("SetGeoTransform {}", path);
        Dataset dataset = gdal.Open(path, gdalconst.GA_Update);
        dataset.SetProjection(getProjection());
        double[] calcRet = PythonHttpUtil.calcTransform(ArrayUtils.sub(latLonList, 0, 10), imageConfig.getWidth());
        dataset.SetGeoTransform(calcRet);
        dataset.delete();
    }

    private void generateXmlAndShp(AssistCacheData orbitCacheData, BandCacheInfo bandInfo, int caclPointIndex) {
        File xmlFile = new File(bandInfo.getTiffPath().replace(".tif", ".xml"));
        AssistXmlData data = new AssistXmlData();
        data.initHN01(getSatellite().getEnName());
        data.setSatellite(getSatellite().getEnName());
        data.setTaskID(fileInfo.getTaskId());
        data.setXmlName(xmlFile.getName());
        data.setReceiveStation(stationName);
        data.setFrameIndexofTask(String.valueOf(bandInfo.getImageCount()));
        data.setImageName(xmlFile.getParentFile().getName());
        data.setProductID(data.getSatellite());
        caclPointIndex = caclPointIndex + 1000;
        BigDecimal[] latLonList = calcCornersMix(orbitCacheData, caclPointIndex);
        data.setUpperLeftLatitude(latLonList[0].toString());
        data.setUpperLeftLongitude(latLonList[1].toString());
        data.setUpperRightLatitude(latLonList[2].toString());
        data.setUpperRightLongitude(latLonList[3].toString());
        data.setLowerRightLatitude(latLonList[4].toString());
        data.setLowerRightLongitude(latLonList[5].toString());
        data.setLowerLeftLatitude(latLonList[6].toString());
        data.setLowerLeftLongitude(latLonList[7].toString());
        data.setCenterLatitude(latLonList[8].toString());
        data.setCenterLongitude(latLonList[9].toString());

        Integer centerIndex = caclPointIndex + imageConfig.getHeight() / 2;
        CameraData centerCam = orbitCacheData.getCameraDataList().get(centerIndex);
        centerCam.calcImageTime();
        LocalDateTime imageTime = DateUtil.toLocalDateTime(centerCam.getUtcTime().longValue() * 1000);
//        imageTime.plusHours(8);
        data.setProduceTime(imageTime.toString());
        data.setImagingTime(data.getProduceTime());
        GnssData centerGnss = orbitCacheData.getGnssDataList().get(centerIndex / 64);
        data.setSatelliteX(centerGnss.getSatelliteX().toString());
        data.setSatelliteY(centerGnss.getSatelliteY().toString());
        data.setSatelliteZ(centerGnss.getSatelliteZ().toString());
        data.setSatelliteVelX(centerGnss.getSatelliteVelX().toString());
        data.setSatelliteVelY(centerGnss.getSatelliteVelY().toString());
        data.setSatelliteVelZ(centerGnss.getSatelliteVelZ().toString());

        BigDecimal[] satEcefInfo = PythonHttpUtil.ecef2geodetic(centerGnss.getSatelliteX(), centerGnss.getSatelliteY(), centerGnss.getSatelliteZ());
        data.setSatelliteLat(satEcefInfo[0].toString());
        data.setSatelliteLon(satEcefInfo[1].toString());
        data.setSatelliteAlt(satEcefInfo[2].toString());
        data.setSemimajorAxis(centerGnss.getSemimajor_axis());
        data.setEccentricity(centerGnss.getEccentricity());
        data.setInclination(centerGnss.getInclination());
        data.setRAAN(centerGnss.getAscending_node());
        data.setArgumentofPeriapsis(centerGnss.getArgument_perigee());
        data.setMeanAnomaly(centerGnss.getMean_anomaly());

        List<AssistSensorData> sensorList = new ArrayList<>();
        data.setSensorList(sensorList);
        SensorData centerASensor = orbitCacheData.getSensorADataList().get(centerIndex / 256);
        sensorList.add(AssistSensorData.builder().starSensor("A")
                .Q4(centerASensor.getSensor_q4().toString())
                .Q1(centerASensor.getSensor_q1().toString())
                .Q2(centerASensor.getSensor_q2().toString())
                .Q3(centerASensor.getSensor_q3().toString()).build());
        SensorData centerBSensor = orbitCacheData.getSensorBDataList().get(centerIndex / 256);
        sensorList.add(AssistSensorData.builder().starSensor("B")
                .Q4(centerBSensor.getSensor_q4().toString())
                .Q1(centerBSensor.getSensor_q1().toString())
                .Q2(centerBSensor.getSensor_q2().toString())
                .Q3(centerBSensor.getSensor_q3().toString()).build());

        AttitudeData centerAtt = orbitCacheData.getAttitudeDataList().get(centerIndex / 128);
        data.setRoll(centerAtt.getRoll());
        data.setPitch(centerAtt.getPitch());
        data.setYaw(centerAtt.getYaw());


        BigDecimal[] satInfo = {centerGnss.getSatelliteX(), centerGnss.getSatelliteY(), centerGnss.getSatelliteZ()};
        Map<String, BigDecimal> satMap = PythonHttpUtil.calcSolarInfo(imageTime.toInstant(ZoneOffset.ofHours(8)).toEpochMilli() / 1000, latLonList[9], latLonList[8], satInfo);
        data.setSolarAzimuth(String.valueOf(satMap.get("solarAzimuth")));
        data.setSolarElevation(String.valueOf(satMap.get("solarElevation")));
        data.setSatelliteAzimuth(String.valueOf(satMap.get("satelliteAzimuth")));
        data.setSatelliteElevation(String.valueOf(satMap.get("satelliteElevation")));
        try {
            XmlUtils.generateXml(data, xmlFile.getPath());
        } catch (Exception e) {
            log.error(xmlFile.getPath() + "生成失败", e);
        }
        ShapeFileWriterUtils.writePointData(xmlFile.getPath().replaceAll(".xml", ".shp"),
                Polygon.class,
                //Polygon信息
                Double.valueOf(data.getUpperLeftLongitude()), Double.valueOf(data.getUpperLeftLatitude()),
                Double.valueOf(data.getUpperRightLongitude()), Double.valueOf(data.getUpperRightLatitude()),
                Double.valueOf(data.getLowerRightLongitude()), Double.valueOf(data.getLowerRightLatitude()),
                Double.valueOf(data.getLowerLeftLongitude()), Double.valueOf(data.getLowerLeftLatitude()),
                Double.valueOf(data.getUpperLeftLongitude()), Double.valueOf(data.getUpperLeftLatitude()));
        String absolutePath = bandInfo.getTiffPath();
        if (StringUtils.isNotBlank(fileInfo.getDownloadPath())) {
            absolutePath = bandInfo.getTiffPath().replace(new File(fileInfo.getDownloadPath()).getParent(), StringUtils.EMPTY);
        }
        writeTiffInfo(bandInfo.getTiffPath(), latLonList);
//        asyncSendOrderly(new ReleaseGeoInfo(getSatellite().getId(), bandInfo.getTiffPath(), absolutePath));
    }

    /**
     * 计算标准影像四至点和中心点的经纬度信息
     *
     * @param orbitCacheData
     */
    private BigDecimal[] calcCornersMix(AssistCacheData orbitCacheData, int line) {
        int width = imageConfig.getWidth();
        int halfWidth = width / 2,
                quarterWidth = width / 4;
        int[][] coordinates = {{0, line}, {width, line}, {width, line + width}, {0, line + width}, {halfWidth, line + halfWidth},
                {halfWidth, line + quarterWidth}, {3 * quarterWidth, line + halfWidth},
                {halfWidth, line + 3 * quarterWidth}, {quarterWidth, line + halfWidth}};
        BigDecimal altitude = new BigDecimal(1);
        Map<BigDecimal, GnssData> gnssDataMap = orbitCacheData.getGnssDataList().stream()
                .collect(Collectors.toMap(GnssData::getImageTime, Function.identity(), (key1, key2) -> key2));
        Map<BigDecimal, SensorData> sensorADataMap = orbitCacheData.getSensorADataList().stream()
                .collect(Collectors.toMap(SensorData::getImageTime, Function.identity(), (key1, key2) -> key2));
        Map<BigDecimal, SensorData> sensorBDataMap = orbitCacheData.getSensorBDataList().stream()
                .collect(Collectors.toMap(SensorData::getImageTime, Function.identity(), (key1, key2) -> key2));
        BigDecimal[] lon_lats = ArrayUtils.newArray(coordinates.length * coordinates[0].length);
        for (int index = 0; index < coordinates.length; index++) {
            //X,Y
            int[] subCod = coordinates[index];
            CameraData cameraData = orbitCacheData.getCameraDataList().get(subCod[1]);
            cameraData.calcImageTime();
            BigDecimal[] position = GeometryUtil.calcGNSS(cameraData.getImageTime(), gnssDataMap);
            BigDecimal[] sensorA = GeometryUtil.calcSphere(cameraData.getImageTime(), sensorADataMap);
            BigDecimal[] sensorB = GeometryUtil.calcSphere(cameraData.getImageTime(), sensorBDataMap);
            //lat, lon, alt
            BigDecimal[] latInfo = GeometryUtil.calcQuaternion(cameraData, position, altitude, sensorA, sensorB, subCod);
            lon_lats[index * 2] = latInfo[0];
            lon_lats[index * 2 + 1] = latInfo[1];
            log.info("latInfo===>>> {},{}", latInfo[0], latInfo[1]);
        }
        return lon_lats;
    }

    private void validateCount(String hexData, String mapKey) {
        Long pckCount = Long.parseLong(StrUtil.subWithLength(hexData, 0, 4 * 2), 16);
        Long prePckCount = dataCount.get(mapKey);
        if (prePckCount.equals(0)) {
            dataCount.put(mapKey, pckCount);
            return;
        }
        if (pckCount - prePckCount > 1) {
            log.error("{} 数据帧缺失{}==={}", mapKey, pckCount, prePckCount);
            dataCount.put(mapKey, pckCount);
        } else {
            dataCount.put(mapKey, pckCount++);
        }

    }

    private BandDataInfo getBandInfo() {
        BandDataInfo bandDataInfo = new BandDataInfo(1);
        BandTiffInfo bandTiffInfo = new BandTiffInfo(imageConfig.getWidth(), imageConfig.getHeight(), imageConfig.getRepeatHeight());
        bandDataInfo.setTiffInfo(bandTiffInfo);
        bandDataInfo.setImageCount(imageCount);
        bandDataInfo.getHexDataList().addAll(hexDataList);
        for (int index = 0; index < REPEAT_SPLIT_SIZE; index++) {
            hexDataList.remove(0);
        }
        return bandDataInfo;
    }

    private void handleImageData(String handleHexData) throws Exception {
        hexDataList.add(handleHexData);
        if (hexDataList.size() >= SPLIT_SIZE) {
            imageCount++;
            log.info("{} thread {}", orbitGroup, imageCount);
            BandDataInfo bandDataInfo = getBandInfo();
            String redisKey = String.format(RedisGlobalConstant.HASH_SMC_IMAGE_SATELLITE_PRODUCE, satellite.getEnName(), orbitGroup);
            BandCacheInfo cacheBandInfo = BandCacheInfo.builder().imageCount(bandDataInfo.getImageCount())
                    .isComplete(false)
                    .orbitGroup(orbitGroup)
                    .redisKey(redisKey)
                    .build();
            ServiceUtil.getRedisService().hSet(redisKey, cacheBandInfo.getImageKey(), JacksonUtil.toJsonString(cacheBandInfo));
//            BlockingQueueThreadPool.getInstance().execute(new Hn1ImageThread(bandDataInfo, imageConfig, satellite, cacheBandInfo));
        }
    }

    private void handleSlicetData(String dataBuff) {
        //暂未做处理
    }

    /**
     * 辅助文件拆分 64*512字节
     *
     * @param hexData
     */
    private void handleAssistData(String hexData) {
        int endCounter = 7;
        AtomicInteger endCount = new AtomicInteger(0);
        List<String> cameraList = new ArrayList<>(), payloadList = new ArrayList<>();
        StringBuffer payloadBuffe = new StringBuffer();
        RegexUtil.getPosList("1ACFFC7D", hexData).forEach(index -> {
            String assistData = hexData.substring(index, index + (64 * 2));
            int currentCounter = Integer.parseInt(assistData.substring(4 * 2, 5 * 2), 16);
            if (currentCounter == 0) {
                cameraList.add(assistData.substring(4 * 2, 48 * 2));
                payloadBuffe.append(assistData.substring(48 * 2));
            } else {
                cameraList.add(assistData.substring(4 * 2, 22 * 2));
                payloadBuffe.append(assistData.substring(22 * 2));
                if (currentCounter == endCounter) {
                    payloadList.add(payloadBuffe.toString());
                    int curIndex = endCount.getAndAdd(1) * 8;
                    cameraList.set(curIndex, cameraList.get(curIndex).concat(payloadBuffe.substring(293 * 2, 300 * 2)));
                    payloadBuffe.setLength(0);
                }
            }
        });
        CameraData nullData = null;
        for (String data : cameraList) {
            if (data.length() >= 18) {
                nullData = analyzeCameraAssistLine(data, nullData);
            }
        }
        payloadList.forEach(data -> {
            if (data.length() >= 18) {
                analyzePayloadAssist(data);
            }
        });
    }

    /**
     * 解析:
     * GNSS数据
     * 星敏数据
     * 姿态数据
     *
     * @param data
     */
    private void analyzePayloadAssist(String data) {
        GnssData gnssData = GnssData.builder()
                .UTC_total_second(transLong(data.substring(15 * 2, 19 * 2)))
                .UTC_total_ms(transLong(data.substring(19 * 2, 21 * 2)))
                .satelliteX(transToBigDecimal(data.substring(21 * 2, 25 * 2)))
                .satelliteY(transToBigDecimal(data.substring(25 * 2, 29 * 2)))
                .satelliteZ(transToBigDecimal(data.substring(29 * 2, 33 * 2)))
                .satelliteVelX(transToBigDecimal(data.substring(33 * 2, 37 * 2)))
                .satelliteVelY(transToBigDecimal(data.substring(37 * 2, 41 * 2)))
                .satelliteVelZ(transToBigDecimal(data.substring(41 * 2, 45 * 2)))
                .position_type(String.format("%04d", (HexUtil.hexToBytes(data.substring(45 * 2, 46 * 2))[0] & 0x0f)))
                .semimajor_axis(transToFloat(data.substring(46 * 2, 50 * 2)))
                .eccentricity(transToFloat(data.substring(50 * 2, 54 * 2)))
                .inclination(transToFloat(data.substring(54 * 2, 58 * 2)))
                .ascending_node(transToFloat(data.substring(58 * 2, 62 * 2)))
                .argument_perigee(transToFloat(data.substring(62 * 2, 66 * 2)))
                .mean_anomaly(transToFloat(data.substring(66 * 2, 70 * 2)))
                .build();
        gnssData.setSatellite(SatelliteEnum.HN01);
        getCacheData().getGnssDataList().add(gnssData);

        HnGnssData excelData = new HnGnssData();
        BeanUtil.copyProperties(gnssData, excelData);
        excelData.setSemi_major_axis(gnssData.getSemimajor_axis());
        pushDataToExecl(excelData);

        analyzeAttitudeAssist(data.substring(70 * 2, 100 * 2) + data.substring(130 * 2, 146 * 2));
        analyzeAttitudeAssist(data.substring(100 * 2, 130 * 2) + data.substring(146 * 2, 165 * 2));

        String effectiveness = String.format("%08d", (HexUtil.hexToBytes(data.substring(257 * 2, 258 * 2))[0] & 0xf0));
        //ABAB
        analyzeSensorAssist(true, data.substring(165 * 2, 188 * 2), effectiveness.substring(0, 2));
        analyzeSensorAssist(false, data.substring(211 * 2, 234 * 2), effectiveness.substring(2, 4));
        analyzeSensorAssist(true, data.substring(188 * 2, 211 * 2), effectiveness.substring(4, 6));
        analyzeSensorAssist(false, data.substring(234 * 2, 257 * 2), effectiveness.substring(6, 8));
    }

    private void analyzeSensorAssist(boolean isSensorA, String hexData, String effectiveness) {
        SensorData data = SensorData.builder()
                .sensor_second(transLong(hexData.substring(0 * 2, 4 * 2)))
                .sensor_ms((Integer.parseInt(hexData.substring(4 * 2, 5 * 2), 16) * 65536 + Integer.parseInt(hexData.substring(5 * 2, 7 * 2), 16)) * 4096)
                .sensor_q4(BigDecimalUtil.divide(transBitInt(hexData.substring(7 * 2, 11 * 2)), 2147483647))
                .sensor_q1(BigDecimalUtil.divide(transBitInt(hexData.substring(11 * 2, 15 * 2)), 2147483647))
                .sensor_q2(BigDecimalUtil.divide(transBitInt(hexData.substring(15 * 2, 19 * 2)), 2147483647))
                .sensor_q3(BigDecimalUtil.divide(transBitInt(hexData.substring(19 * 2, 23 * 2)), 2147483647))
                .sensor_effect(effectiveness)
                .build();
        data.setSatellite(SatelliteEnum.HN01);
        if (isSensorA) {
            getCacheData().getSensorADataList().add(data);
            SensorDataA dataA = new SensorDataA();
            BeanUtil.copyProperties(data, dataA);
            pushDataToExecl(dataA);
        } else {
            SensorDataB dataB = new SensorDataB();
            BeanUtil.copyProperties(data, dataB);
            getCacheData().getSensorBDataList().add(data);
            pushDataToExecl(dataB);
        }
    }

    private void analyzeAttitudeAssist(String hexData) {
        AttitudeData attitudeData = AttitudeData.builder()
                .satellite_second(transLong(hexData.substring(0 * 2, 4 * 2)))
                .satellite_ms(transLong(hexData.substring(4 * 2, 6 * 2)))
                .rollVel(transToFloat(hexData.substring(6 * 2, 10 * 2)))
                .pitchVel(transToFloat(hexData.substring(10 * 2, 14 * 2)))
                .yawVel(transToFloat(hexData.substring(14 * 2, 18 * 2)))
                .roll(transToFloat(hexData.substring(18 * 2, 22 * 2)))
                .pitch(transToFloat(hexData.substring(22 * 2, 26 * 2)))
                .yaw(transToFloat(hexData.substring(26 * 2, 30 * 2)))
                .angularVelX(transToFloat(hexData.substring(30 * 2, 34 * 2)))
                .angularVelY(transToFloat(hexData.substring(34 * 2, 38 * 2)))
                .angularVelZ(transToFloat(hexData.substring(38 * 2, 42 * 2)))
                .angularVelS(transToFloat(hexData.substring(42 * 2, 46 * 2)))
                .build();
        attitudeData.setSatellite(SatelliteEnum.HN01);
        getCacheData().getAttitudeDataList().add(attitudeData);
        pushDataToExecl(attitudeData);
    }


    /**
     * 解析:相机数据
     *
     * @param data
     */
    private CameraData analyzeCameraAssistLine(String data, CameraData preCameraData) {
        Hn01CameraData excelData = Hn01CameraData.builder()
                .loop_count(transInt(data.substring(0 * 2, 2 * 1)))
                .work_mode(String.format("%dH", Integer.parseInt(data.substring(1 * 2, 2 * 2), 16) / 8))
                .output_content(String.format("%dH", Integer.parseInt(data.substring(1 * 2, 2 * 2), 16) % 8))
                .raw_count(transLong(data.substring(2 * 2, 6 * 2)))
                .level_count(data.substring(6 * 2, 7 * 2) + "H")
                .analog_gain(data.substring(7 * 2, 8 * 2) + "H")
                .digital_gain(data.substring(8 * 2, 9 * 2) + "H")
                .algorithm_gear(data.substring(9 * 2, 10 * 2) + "H")
                .exposure_time(transLong(data.substring(10 * 2, 14 * 2)))
                .clock_count(transLong(data.substring(14 * 2, 18 * 2)))
                .build();
        CameraData cameraData = CameraData.builder()
                .packageID(data.substring(0, 1 * 2))
                .cameraID(cameraID)
                .work_mode(excelData.getWork_mode())
                .exposure_time(excelData.getExposure_time())
                .local_count(excelData.getClock_count())
                .analog_gain(String.format("%dH", Integer.parseInt(data.substring(8 * 2, 9 * 2)))).build();
        cameraData.setSatellite(SatelliteEnum.HN01);
        if (data.length() >= 88) {
            excelData.setAIS_enable(data.substring(18 * 2, 19 * 2) + "H");
            excelData.setAlgorithm_parameter(data.substring(19 * 2, 20 * 2) + "H");
            excelData.setFocal_plane_ID(data.substring(20 * 2, 21 * 2));
            excelData.setCompression_ration(data.substring(21 * 2, 22 * 2) + "H");
            excelData.setImage_size(transLong(data.substring(22 * 2, 26 * 2)));
            excelData.setPluse_count(transLong(data.substring(26 * 2, 30 * 2)));
            excelData.setSlice_total(transLong(data.substring(30 * 2, 31 * 2)));
            excelData.setTarget_total(transLong(data.substring(31 * 2, 32 * 2)));
            excelData.setAlgorithm_parameter_flag(data.substring(32 * 2, 33 * 2) + "H");
            cameraData.setPulse_count(excelData.getPluse_count());
        } else if (ObjectUtil.isNotEmpty(preCameraData)) {
            cameraData.setPulse_count(preCameraData.getPulse_count());
        }
        if (data.length() >= 102) {
            cameraData.setTimestamp_broadcast(
                    BigDecimalUtil.add(transBitInt(data.substring(44 * 2, 48 * 2)),
                            BigDecimalUtil.divide(transToBigDecimal(data.substring(48 * 2, 50 * 2)), new BigDecimal(1000))));
            excelData.setTimestamp_broadcast(
                    BigDecimalUtil.add(transBitInt(data.substring(44 * 2, 48 * 2)),
                            BigDecimalUtil.divide(transToBigDecimal(data.substring(48 * 2, 50 * 2)), new BigDecimal(1000))).setScale(4, BigDecimal.ROUND_HALF_UP).toString());
            excelData.setType_timestamp(data.substring(32 * 2, 33 * 2) + "H");
            if (ObjectUtil.isEmpty(lastCameraTimestamp)) {
                lastCameraTimestamp = cameraData.getTimestamp_broadcast();
                cameraData.calcImageTime();
                orbitGroup = LocalDateTimeUtil.format(DateUtil.toLocalDateTime(cameraData.getUtcTime().longValue() * 1000), "yyyyMMdd_HHmmss");
                assistCacheDataMap.put(orbitGroup, new AssistCacheData());
            }
        } else if (ObjectUtil.isNotEmpty(preCameraData)) {
            cameraData.setTimestamp_broadcast(preCameraData.getTimestamp_broadcast());
        }
        getCacheData().getCameraDataList().add(cameraData);
        pushDataToExecl(excelData);
        return cameraData;
    }

    @Override
    public BSatellite getSatellite() {
        return super.getSatellite();
    }

    private void init() {
        gdal.AllRegister();
        gdal.SetConfigOption("GDAL_FILENAME_IS_UTF8", "YES");
        oDriver = gdal.GetDriverByName("GTiff");
        if (oDriver == null) {
            log.error(" GTiff驱动不可用！");
            return;
        }
        String val = "{\"width\":23360,\"height\":23040,\"tiffNameFormat\":\"%s_%s.tif\",\"repeatHeight\":4608,\"srepeatHeight\":750,\"sheight\":3000}";
        this.imageConfig = JacksonUtil.parseObject(val, ImageConfig.class);
        for (HnHandleTypeEnum enums : HnHandleTypeEnum.values()) {
            dataCount.put(enums.name(), 0L);
        }
        dataCount.put(hdrData, 0L);
        this.imageConfig.setOutPath(fileInfo.getOutPath());
        handleMark.put(String.format(HANDLE_START_FMT, HnHandleTypeEnum.ASSIST_DATA.name()), "FA3C55AA");
        handleMark.put(String.format(HANDLE_END_FMT, HnHandleTypeEnum.ASSIST_DATA.name()), "FA3C6699");
        handleMark.put(String.format(HANDLE_START_FMT, HnHandleTypeEnum.IMAGE_DATA.name()), "FA3C2ED3");
        handleMark.put(String.format(HANDLE_END_FMT, HnHandleTypeEnum.IMAGE_DATA.name()), "FA3C2EDA");
        handleMark.put(String.format(HANDLE_START_FMT, HnHandleTypeEnum.SLICE_DATA.name()), "FA3CE6D5");
        handleMark.put(String.format(HANDLE_END_FMT, HnHandleTypeEnum.SLICE_DATA.name()), "FA3CE6DC");
        SPLIT_SIZE = imageConfig.getHeight() / 512;
        REPEAT_SPLIT_SIZE = SPLIT_SIZE - (imageConfig.getRepeatHeight() / 512);

    }

}
package com.ht.cloud.handle;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ObjectUtil;
import com.google.common.collect.ImmutableMap;
import com.ht.cloud.bo.*;
import com.ht.cloud.bo.excel.Hn02CameraData;
import com.ht.cloud.bo.excel.HnGnssData;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.SatelliteEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.handle.thread.factory.BlockingQueueThreadPool;
import com.ht.cloud.util.*;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.gdal.gdal.Band;
import org.gdal.gdal.Dataset;
import org.gdal.gdal.Driver;
import org.gdal.gdal.gdal;
import org.gdal.gdalconst.gdalconst;
import org.locationtech.jts.geom.Polygon;
import org.opencv.core.*;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferUShort;
import java.io.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 后面可以改多线程实现
 */
@Slf4j
public class Hn02ImageProcessor extends ImageProcessor {

    public Hn02ImageProcessor(BSatellite satellite, DataTransFileInfo fileInfo) {
        super(satellite, fileInfo);
    }

    private static int compressionChip1 = 1,
            compressionChip2 = 2,
            compressionChip3 = 3,
            compressionChip0 = 0;

    /**
     * 数据源集合
     */
    private static List<Integer> compressionChipList;

    private Driver oDriver = null;

    /**
     * 不通数据源下的图片计数，用于不通数据源下的图片根据计数匹配
     */
    private Map<Integer, Integer> imageCountMap = new HashMap<>();

    /**
     * 缓存 图片KEY对应所有数据源的图片KEY
     */
    private Map<String, Map<String, BandCacheInfo>> imageKeyMap = new HashMap<>();

    private static Map<String, String> imageModel = new HashMap<>();
    private static Map<String, String> wordkModel = new HashMap<>();
    private static Map<String, String> zipModel = new HashMap<>();

    private static Map<Integer, String> comBandMap = new HashMap<>();
    private static Map<Integer, List<int[]>> comPointMap = new HashMap<>();

    static {
        imageModel.put("A", "正常成像");
        imageModel.put("5", "测试模式");

        wordkModel.put("0", "推扫模式");
        wordkModel.put("1", "滑动模式");
        wordkModel.put("2", "视频模式");
        wordkModel.put("3", "焦面测试静态图");
        wordkModel.put("4", "焦面测试动态图");
        wordkModel.put("5", "控制器测试静态图");
        wordkModel.put("6", "控制器测试动态图");

        zipModel.put("A0", "不压缩");
        zipModel.put("A5", "H.264压缩");
        zipModel.put("AA", "JPEG2000压缩");

        comBandMap.put(compressionChip1, "G1");
        comBandMap.put(compressionChip2, "R");
        comBandMap.put(compressionChip3, "B");
        comBandMap.put(compressionChip0, "G2");
    }

    boolean isDebugEnd = false;
    private static ConcurrentHashMap<Integer, Integer> pngCount = new ConcurrentHashMap<>();
    private static ConcurrentHashMap<String, Integer> pngLockMap = new ConcurrentHashMap<>();

    private int READ_SIZE = 882, SPLIT_SIZE = 0, REPEAT_SPLIT_SIZE = 0,
            AA0 = 125 * 2, AA1 = 350 * 2, A52 = 350 * 2, pckCount = 0, byteIndex = 0, dataLength = 1040 * 2;

    /**
     * 当前数据渠道
     */
    private Integer compressionChip = 0;


    private String syncHeader = "165790EB",
            assistSyncHeader = "1ACFFC7D",
            imageSyncHeader1 = "5544332C",
            imageSyncHeader2 = "AA99554A",
            imageEndHeader = "FFD9",
            xorSyncHeader = "5544332C",
            XOR_KEY1 = "AABBCCDDEE445566",
            XOR_KEY2 = "5566AABBCCDDEE44",
            ASSIST_DATA_HDR = "0FAAAAAAAAAAAA",
            TEMP_PATH = "",
            TEMP_PATH_FMT = "",
            VIDEO_OUT_PATH = "";

    private InputStream in = null;

    @Override
    public void startParse() {
        init();
        File dataFile = FileUtil.file(fileInfo.getSroucePath());
        if(!dataFile.exists()) {
            log.info("{} 不存在",dataFile);
            return;
        }
        TimeInterval timer = DateUtil.timer();
        try {
            log.info("{} 开始解析",dataFile);
            // 一次读多个字节,这里读到的是12Bit,需要转16Bit  16/4*3
            byte[] byteContent = new byte[READ_SIZE];
            in = new FileInputStream(dataFile);
            StringBuffer readData = new StringBuffer();
            while((byteIndex = in.read(byteContent)) != -1) {
                if (isDebugEnd) {
                    log.info("debug 结束");
                    return;
                }
                readData.append(HexUtil.bytesToHex(byteContent).substring(4));
                /*匹配辅助文件开始的位置*/
                int headerIndex = readData.indexOf(syncHeader);
                if (headerIndex != -1) {
                    if (readData.length() - headerIndex < dataLength) {
                        continue;
                    }
                }
                String hexData = readData.substring(headerIndex, headerIndex + dataLength);
                String currModel = StrUtil.subWithLength(hexData, 4 * 2, 2 * 2);
                String hexInfoData = StrUtil.subWithLength(hexData, 0, 15 * 2);
                validateCount(hexInfoData, currModel);
                //数据源
                compressionChip = Integer.parseInt(StrUtil.subWithLength(hexInfoData, 8 * 2, 2 * 1), 16) % 4;
                int validLength = Integer.parseInt(StrUtil.subWithLength(hexInfoData, 9 * 2, 2 * 2), 16);
                String hexDtlData = StrUtil.subWithLength(hexData, 15 * 2, validLength * 2);
                handleHexData(currModel, hexDtlData);
                byteContent = new byte[READ_SIZE];
                readData.delete(headerIndex, headerIndex + dataLength);
            }
        } catch (Exception e) {
            log.error(e.getMessage(),e);
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException e1) {
                }
            }
        }
        while (!pngLockMap.isEmpty()) {
            log.info("等待完成 {}", pngLockMap.keySet());
            ThreadUtil.safeSleep(2000);
        }
        mergeA5Data();
        log.info("读取完成耗时 {} S....", timer.intervalSecond());
    }

    private void handleHexData(String currModel, String hexDtlData) {
        String modelKey = currModel + "_" + compressionChip;
        StringBuilder dataBuff = builderMap.get(modelKey);
        if (null == dataBuff) {
            dataBuff = new StringBuilder();
            builderMap.put(modelKey, dataBuff);
        }
        dataBuff.append(hexDtlData);
        switch (currModel) {
            //推扫 JPEG2000压缩
            case "A0AA":
            case "50AA":
                handleHexDataIng(currModel, dataBuff, AA0);
                break;
            //滑动 JPEG2000压缩 ,暂不处理
            case "A1AA":
            case "51AA":
                handleHexDataIng(currModel, dataBuff, AA1);
                break;
            default:
                //视频 H.264压缩,暂不处理
                handleHexDataIng(currModel, dataBuff, A52);
                break;
        }
    }

    /**
     * 缓存不同 工作模式+数据源的数据
     */
    private Map<String, StringBuilder> builderMap = new HashMap<>();


    /**
     * 缓存视频模式的处理情况
     */
    private Map<Integer, Integer> a5CountMap = new HashMap<>();


    /**
     * 解析出图像数据
     *
     * @param currModel
     * @param dataBuff
     * @param dataLength
     */
    private void handleHexDataIng(String currModel, StringBuilder dataBuff, int dataLength) {
        List<Integer> posList = RegexUtil.getPosList(assistSyncHeader, dataBuff.toString());
        if (compressionChip.intValue() != compressionChip1) {
            handleHexDataIng(currModel, dataBuff.toString(), compressionChip0);
            dataBuff.setLength(0);
        } else if (CollectionUtil.isNotEmpty(posList)) {
            if (posList.size() < 2) {
                //这里等待输出完整
                return;
            }
            for (int index = 0; index < posList.size(); index++) {
                int startIndex = posList.get(index),
                        endIndex = (index + 1) >= posList.size() ? dataBuff.length() : posList.get(index + 1);
                //不需要辅助头
                String imageData = dataBuff.substring(startIndex, endIndex);
                int dataIndex = Integer.parseInt(StrUtil.subWithLength(imageData, 5 * 2, 2 * 2), 16);
                //尾部相同。。即完整数据包
                String assist = StrUtil.subWithLength(imageData, 0, dataLength);
                handleAssistData(assist);
                if (imageData.length() > dataLength) {
                    String imageHexData = StrUtil.subWithLength(imageData, dataLength, endIndex);
                    handleHexDataIng(currModel, imageHexData, dataIndex);
                }
            }
            dataBuff.delete(0, posList.get(posList.size() - 1));
        }
    }

    private void handleHexDataIng(String currModel, String imageHexData, int dataIndex) {
        switch (currModel) {
            //JPEG2000压缩
            case "A0AA":
            case "50AA":
            case "A1AA":
            case "51AA":
                handleImageDataAA(imageHexData);
                break;
            default:
                //视频 H.264压缩
                handleImageDataA5(imageHexData, dataIndex);
                break;
        }
    }

    private boolean isCompleteOrbit(CameraData cameraData) {
        if (ObjectUtil.isNotEmpty(cameraData.getTimestamp_broadcast())) {
            //判断是否完成分轨.超过3600秒
            double timeInterval = BigDecimalUtil.subtract(cameraData.getTimestamp_broadcast(), lastCameraTimestamp).doubleValue();
            if (timeInterval > 3600) {
                writerAllExcel();
                lastCameraTimestamp = cameraData.getTimestamp_broadcast();
                cameraData.calcImageTime();
                orbitGroup = LocalDateTimeUtil.format(DateUtil.toLocalDateTime(cameraData.getUtcTime().longValue() * 1000), "yyyyMMdd_HHmmss");
                AssistCacheData newOrbitCacheData = new AssistCacheData();
                assistCacheDataMap.put(orbitGroup, newOrbitCacheData);
                assistMarkMap.clear();
                return true;
            }
            return false;
        }
        return false;
    }

    /**
     * 输出多个文件，转MP4,
     * 需要临时文件，放置多个数据源文件夹，便于用包头做联合合并
     *
     * @param imageHexData
     */
    private void handleImageDataA5(String imageHexData, int dataIndex) {
        if (compressionChip == 0) {
            log.info("==>>>{}", dataIndex);
        }
        if (dataIndex > 0) {
            return;
        }
        Integer cacheCount = a5CountMap.get(compressionChip);
        if (ObjectUtil.isNull(cacheCount)) {
            cacheCount = 0;
        }
        cacheCount++;
        final Integer fCacheCount = cacheCount;
        a5CountMap.put(compressionChip, cacheCount);
        BlockingQueueThreadPool.getBlock10().execute(()->{
            TimeInterval time =  DateUtil.timer();
            String lockKey = ""+compressionChip+"_"+fCacheCount;
            pngLockMap.put(lockKey, 1);
            String imageData = CalculateUtil.xor8ByteHex(imageHexData, XOR_KEY1);
            String filePath = String.format(TEMP_PATH_FMT, compressionChip,fCacheCount,"dat");
            FileUtil.writeBytes(HexUtil.hexToBytes(imageData), filePath);
            String mp4Path = filePath.substring(0,filePath.length()-4).concat(".mp4");
            FfmpegUtil.transferMp4(filePath,mp4Path);
            String pngPath = filePath.substring(0,filePath.length()-4).concat(".png");
            FfmpegUtil.extractPng(mp4Path, pngPath);
            Integer checkCount = pngCount.get(compressionChip);
            if(ObjectUtil.isEmpty(checkCount)) {
                checkCount = 0;
            }
            checkCount = checkCount+1;
            pngCount.put(compressionChip, checkCount);
            pngLockMap.remove(lockKey);
            log.info("耗时{}s", time.intervalSecond());
        });
    }
    /**
     * 找到临时文件夹，做文件对比合并
     */
    private void mergeA5Data() {
        if(pngCount.isEmpty()) {
            return ;
        }
        log.info("开始合并PNG");
        String tempVideoPath = TEMP_PATH + File.separator + "Video";
        FileUtils.checkFolder(tempVideoPath);
        for (Integer curPckCount : pngCount.keySet()) {
            /* 数据必须完整*/
            if (pngCount.get(curPckCount) > 3) {
                Mat png1Mat = Imgcodecs.imread(String.format(TEMP_PATH_FMT, 1, curPckCount,"png"));
                Mat png2Mat = Imgcodecs.imread(String.format(TEMP_PATH_FMT, 2, curPckCount,"png"));
                Mat png3Mat = Imgcodecs.imread(String.format(TEMP_PATH_FMT, 3, curPckCount,"png"));
                Mat png4Mat = Imgcodecs.imread(String.format(TEMP_PATH_FMT, 4, curPckCount,"png"));
                Mat mergeMat = new Mat(),flipMat =new Mat() ;
                List<Mat> matList = new ArrayList<>();
                matList.add(png1Mat);
                matList.add(png2Mat);
                matList.add(png3Mat);
                matList.add(png4Mat);
                Core.vconcat(matList, mergeMat);
                Core.flip(mergeMat, flipMat, -1);
                Imgcodecs.imwrite(tempVideoPath + File.separator + String.format("%05d.png", curPckCount), flipMat);
            }
        }
        log.info("开始生成AVI");
        String regexp = tempVideoPath+ File.separator+"%05d.png",
            outPath = VIDEO_OUT_PATH+File.separator+new File(fileInfo.getOutPath()).getName()+".avi";
        FfmpegUtil.mergeAvi(regexp, outPath);

        log.info("开始清理临时文件");
        FileUtils.clean(TEMP_PATH);
    }

    private Map<String,Integer> dataCount = new HashMap<>();
    private Map<String,String> dataCountDesc = new HashMap<>();

    private void validateCount(String hexData,String mapKey) {
        pckCount = Integer.parseInt(StrUtil.subWithLength(hexData,6*2,2*2),16);
        int prePckCount = dataCount.get(mapKey);
        if(prePckCount == 0) {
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

    private BandDataInfo getBandInfo(int compressionChip) {
        imageCountMap.put(compressionChip, imageCountMap.get(compressionChip) + 1);
        BandDataInfo bandDataInfo = new BandDataInfo(1);
        BandTiffInfo bandTiffInfo = new BandTiffInfo(imageConfig.getWidth(), imageConfig.getHeight(), imageConfig.getRepeatHeight());
        bandDataInfo.setTiffInfo(bandTiffInfo);
        bandDataInfo.setImageCount(imageCountMap.get(compressionChip));
        return bandDataInfo;
    }

    private Map<Integer, List<String>> hexDataMap = new HashMap<>();
    private Map<Integer, StringBuilder> imageAreaBuffMap = new HashMap<>();

    /**
     * @param handleHexData
     */
    private void handleImageDataAA(String handleHexData) {
        StringBuilder imageAreaBuff = imageAreaBuffMap.get(compressionChip);
        if (StrUtil.isNotBlank(handleHexData)) {
            imageAreaBuff.append(handleHexData);
        }
        List<Integer> posList = RegexUtil.getPosList(imageSyncHeader1, imageAreaBuff.toString());
        posList.addAll(RegexUtil.getPosList(imageSyncHeader2, imageAreaBuff.toString()));
        if (CollectionUtil.isNotEmpty(posList)) {
            posList.sort((a, b) -> {
                return a.compareTo(b);
            });
            StringBuilder jpgData = new StringBuilder();
            int lastPos = 0, imageDataLength = 2048;
            for (int index = 0; index < posList.size(); index++) {
                int pos = posList.get(index), nexPos = (index + 1) >= posList.size() ? imageAreaBuff.length() : posList.get(index + 1);
                String checkImageData = imageAreaBuff.substring(pos, nexPos);
                //确定密钥，用来解密
                String useXorKey = xorSyncHeader.equals(checkImageData.substring(0, 8)) ? XOR_KEY1 : XOR_KEY2;
                int totalImageSize = checkImageData.length() % imageDataLength != 0 ? checkImageData.length() / imageDataLength + 1 : checkImageData.length() / imageDataLength;
                for (int imgIndex = 0; imgIndex < totalImageSize; imgIndex++) {
                    int endLength = imgIndex + 1 == totalImageSize ? checkImageData.length() : (imgIndex + 1) * imageDataLength;
                    String imageData = checkImageData.substring(imgIndex * imageDataLength, endLength);
                    imageData = CalculateUtil.xor8ByteHex(imageData, useXorKey);
                    int endPos = imageData.indexOf(imageEndHeader);
                    if (endPos > -1 && endPos % 2 == 0) {
                        endPos += imageEndHeader.length();
                        jpgData.append(imageData.substring(0, endPos));
                        hexDataMap.get(compressionChip).add(jpgData.substring(32));
                        generateTiff(compressionChip, false);
                        //标记图像的最后位置
                        lastPos = imgIndex * imageDataLength + endPos;
                        break;
                    } else {
                        jpgData.append(imageData);
                    }
                }
                /**
                 *  有完整的JPG图像,移除图像数据,并递归寻找下一包图像数据
                 */
                if (lastPos > 0) {
                    imageAreaBuff.delete(posList.get(0), posList.get(0) + lastPos);
                    handleImageDataAA(null);
                    break;
                }
            }

        }
    }

    /**
     * 缓存多余的图像数据
     */
    private Map<Integer, List<double[]>> cacheImageDataMap = new HashMap<>();

    private void generateTiff(int compressionChip, boolean isOrbit) {
        /**
         * 满足固有行数，或者是分轨的情况下，满足固有行数除以2，才可以输出图片
         */
        if (hexDataMap.get(compressionChip).size() >= SPLIT_SIZE
//                || (isOrbit && hexDataMap.get(compressionChip).size() >= SPLIT_SIZE / 2)) {
                || isOrbit) {
            BandDataInfo bandDataInfo = getBandInfo(compressionChip);
            String redisKey = String.format(RedisGlobalConstant.HASH_SMC_IMAGE_SATELLITE_PRODUCE, satellite.getEnName(), orbitGroup);
            BandCacheInfo cacheBandInfo = BandCacheInfo.builder().imageCount(bandDataInfo.getImageCount())
                    .isComplete(false)
                    .orbitGroup(orbitGroup)
                    .compressionChip(compressionChip)
                    .redisKey(redisKey)
                    .bandData(bandDataInfo)
                    .build();
            List<double[]> cacheDataList = cacheImageDataMap.get(compressionChip);
            int totalSize = hexDataMap.get(compressionChip).size(), initSize = cacheDataList.size();
            CountDownLatch count = new CountDownLatch(totalSize);
            ConcurrentHashMap<Integer, List<double[]>> dataMap = new ConcurrentHashMap();
            for (int index = 0; index < totalSize; index++) {
                String imageData = hexDataMap.get(compressionChip).get(index);
                final int addIndex = index;
                CachedThreadPoolSingleton.getInstance().execute(() -> {
                    byte[] dataByte = HexUtil.hexToBytes(imageData);
                    short[] curData = null;
                    try {
                        BufferedImage readImage = ImageIO.read(new ByteArrayInputStream(dataByte));
                        curData = ((DataBufferUShort) readImage.getData().getDataBuffer()).getData();
                    } catch (Exception e) {
                        log.info(e.getMessage(), e);
                        curData = new short[64 * 3960];
                    }
                    dataMap.put(addIndex, ArrayUtils.splitDataList(ArrayUtils.transDoubleArrays(curData), 3960));
                    count.countDown();
                });
            }
            try {
                count.await();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
            dataMap.keySet().stream().sorted().forEach(item -> {
                cacheDataList.addAll(dataMap.get(item));
            });
            dataMap.clear();
            hexDataMap.get(compressionChip).clear();
            bandDataInfo.setDataArray(new double[imageConfig.getHeight()][imageConfig.getWidth()]);
            List<double[]> calcDataList = cacheDataList.subList(0, imageConfig.getHeight());
            for (int dataIndex = 0; dataIndex < calcDataList.size(); dataIndex++) {
                bandDataInfo.getDataArray()[dataIndex] = calcDataList.get(dataIndex);
            }
            if (isOrbit) {
                cacheDataList.clear();
            } else {
                remvoeData(cacheDataList, REPEAT_SPLIT_SIZE);
            }
            /**
             * 使用轨道日期+图片序列号+数据源ID，做唯一KEY值，
             * 这里4个渠道的图片信息，都需要存入到缓存里面，4个渠道的图片，都生成完成之后，再进行图片融合及定位
             */
            Map<String, BandCacheInfo> imageMap = imageKeyMap.get(cacheBandInfo.getImageKey());
            if (CollectionUtil.isEmpty(imageMap)) {
                imageMap = new HashMap<>();
            }
            imageMap.put(cacheBandInfo.getComChipKey(), cacheBandInfo);
            imageKeyMap.put(cacheBandInfo.getImageKey(), imageMap);

            Set<String> comKeySet = new HashSet<>();
            imageKeyMap.keySet().forEach(checkKey -> {
                //波段完整的情况下
                if (imageKeyMap.get(checkKey).size() == 4) {
                    comKeySet.add(checkKey);
                }
            });
            //为了保证四至点计算更准确，多缓存多张图片的辅助数据
            if (comKeySet.size() == checkImageSize) {
                List<String> keyList = comKeySet.stream().collect(Collectors.toList());
                keyList.sort((a, b) -> a.compareTo(b));
                String checkKey = keyList.get(0);
                startProductXml(checkKey, imageKeyMap.get(checkKey));
                imageKeyMap.remove(checkKey);
                System.gc();
            }
        }
    }

    private int checkImageSize = 3;
    private BigDecimal lastCameraTimestamp = null;
    private Map<String, AssistCacheData> assistCacheDataMap = new HashMap<>();
    private StringBuffer payloadBuffer = new StringBuffer();

    /**
     * 辅助数据解析
     *
     * @param assistData
     */
    private void handleAssistData(String assistData) {
        analyzeCameraAssist(assistData.substring(0, 50 * 2), null);
        if (ASSIST_DATA_HDR.equals(assistData.substring(50 * 2, 57 * 2))) {
            payloadBuffer = new StringBuffer(assistData.substring(50 * 2));
        } else {
            payloadBuffer.append(assistData.substring(50 * 2));
        }
        if (payloadBuffer.length() == 600) {
            analyzePayloadAssist(payloadBuffer.toString());
            payloadBuffer.setLength(0);
        }
    }


    /**
     * 辅助数据去重
     */
    private Map<String, Boolean> assistMarkMap = new HashMap<>();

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
        gnssData.setSatellite(SatelliteEnum.HN02);
        String checkKey = "gnss_" + gnssData.getImageTime();
        if (!assistMarkMap.containsKey(checkKey)) {
            getCacheData().getGnssDataList().add(gnssData);
            HnGnssData excelData = new HnGnssData();
            BeanUtil.copyProperties(gnssData, excelData);
            excelData.setSemi_major_axis(gnssData.getSemimajor_axis());
            pushDataToExecl(excelData);
            assistMarkMap.put(checkKey, true);
        }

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
        data.setSatellite(SatelliteEnum.HN02);
        if (isSensorA) {
            String checkKey = "sensorA_" + data.getImageTime();
            if (!assistMarkMap.containsKey(checkKey)) {
                getCacheData().getSensorADataList().add(data);
                SensorDataA dataA = new SensorDataA();
                BeanUtil.copyProperties(data, dataA);
                pushDataToExecl(dataA);
                assistMarkMap.put(checkKey, true);
            }
        } else {
            String checkKey = "sensorB_" + data.getImageTime();
            if (!assistMarkMap.containsKey(checkKey)) {
                SensorDataB dataB = new SensorDataB();
                BeanUtil.copyProperties(data, dataB);
                getCacheData().getSensorBDataList().add(data);
                pushDataToExecl(dataB);
                assistMarkMap.put(checkKey, true);
            }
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
        attitudeData.setSatellite(SatelliteEnum.HN02);
        String checkKey = "attitude_" + attitudeData.getImageTime();
        if (!assistMarkMap.containsKey(checkKey)) {
            getCacheData().getAttitudeDataList().add(attitudeData);
            pushDataToExecl(attitudeData);
            assistMarkMap.put(checkKey, true);
        }
    }

    private void startProductXml(String curImageKey, Map<String, BandCacheInfo> checkBandMap) {
        BandCacheInfo anyCacheInfo = checkBandMap.values().stream().collect(Collectors.toList()).get(0);
        String curOrbitGroup = anyCacheInfo.getOrbitGroup();
        log.info("开始校验处理{} 的数据", anyCacheInfo.getImageKey());
        AssistCacheData orbitCacheData = assistCacheDataMap.get(curOrbitGroup);
        double[][] bandG1 = checkBandMap.get(String.format("%s_%02d", curImageKey, compressionChip1)).getBandData().getDataArray();
        double[][] bandR = checkBandMap.get(String.format("%s_%02d", curImageKey, compressionChip2)).getBandData().getDataArray();
        double[][] bandB = checkBandMap.get(String.format("%s_%02d", curImageKey, compressionChip3)).getBandData().getDataArray();
        double[][] bandG2 = checkBandMap.get(String.format("%s_%02d", curImageKey, compressionChip0)).getBandData().getDataArray();

        //初始化TIFF数据,及文件夹路径
        BandDataInfo bandData = anyCacheInfo.getBandData();
        BandTiffInfo tiffInfo = bandData.getTiffInfo();
        tiffInfo.setSubFolder(anyCacheInfo.getImageKey());
        tiffInfo.setOutPath(imageConfig.getOutPath());
        tiffInfo.setFolder(anyCacheInfo.getOrbitGroup());
        String tiffName = String.format(imageConfig.getTiffNameFormat(), satellite.getEnName(), tiffInfo.getSubFolder());
        tiffInfo.setTiffName(tiffName);
        anyCacheInfo.setTiffPath(tiffInfo.getTiffPath());
        FileUtils.mkdir(tiffInfo.getPath());

        //当前分轨的图像都已经处理完成，开始定位生成数据
        CameraData cameraData = generateXmlAndShp(orbitCacheData, anyCacheInfo, 0);
        double[][] g1Data = radiometricCorrectionRGB(cameraData, bandG1, compressionChip1),
                rData = radiometricCorrectionRGB(cameraData, bandR, compressionChip2),
                bData = radiometricCorrectionRGB(cameraData, bandB, compressionChip3),
                g2Data = radiometricCorrectionRGB(cameraData, bandG2, compressionChip0);

        remvoeData(orbitCacheData.getCameraDataList(), REPEAT_SPLIT_SIZE);

        /*图像重采样与叠加*/
        Mat g1Mat = MatUtil.getMat(g1Data, CvType.CV_8U),
                rMat = MatUtil.getMat(rData, CvType.CV_8U),
                bMat = MatUtil.getMat(bData, CvType.CV_8U),
                g2Mat = MatUtil.getMat(g2Data, CvType.CV_8U),
                reG1Mat = new Mat(),
                reRMat = new Mat(),
                reBMat = new Mat(),
                reG2Mat = new Mat();
        int height = g1Data.length * 2, width = g1Data[0].length * 2;

        Imgproc.resize(g1Mat, reG1Mat, new Size(width, height), 0.00, 0.00, Imgproc.INTER_CUBIC);
        Imgproc.resize(rMat, reRMat, new Size(width, height), 0.00, 0.00, Imgproc.INTER_CUBIC);
        Imgproc.resize(bMat, reBMat, new Size(width, height), 0.00, 0.00, Imgproc.INTER_CUBIC);
        Imgproc.resize(g2Mat, reG2Mat, new Size(width, height), 0.00, 0.00, Imgproc.INTER_CUBIC);
        Mat addGMat = new Mat(), divGMat = new Mat();
        Core.add(reG1Mat, reG2Mat, addGMat);
        Core.divide(addGMat, new Scalar(2.0), divGMat);
        //TIFF生成
        writeTiff(tiffInfo, ImmutableMap.of(1, divGMat, 0, reBMat, 2, reRMat));

        //GBR 快试图生成
        Mat lrMat = MatUtil.linearStretch(reRMat),
                lgMat = MatUtil.linearStretch(divGMat),
                lbMat = MatUtil.linearStretch(reBMat);
        Mat merge = new Mat(), outGbrMat = new Mat(), thumb = new Mat();
        Core.merge(Arrays.asList(lgMat, lbMat, lrMat), merge);
        Imgproc.resize(merge, outGbrMat, new Size(1024, 1024));
        Imgcodecs.imwrite(anyCacheInfo.getTiffPath().replaceAll(".tif", ".jpg"), outGbrMat);
        Imgproc.resize(merge, thumb, new Size(256, 256));
        Imgcodecs.imwrite(anyCacheInfo.getTiffPath().replaceAll(".tif", "_thumb.jpg"), outGbrMat);
    }

    private BigDecimal[] cruLatLonList;

    private void writeTiff(BandTiffInfo tiffInfo, Map<Integer, Mat> matMap) {
        int numBands = 3;
        Dataset dataset = oDriver.Create(tiffInfo.getTiffPath(), tiffInfo.getWidth() * 2, tiffInfo.getWidth() * 2, numBands, gdalconst.GDT_Int16);
        for (int bandIndex = 0; bandIndex < numBands; bandIndex++) {
            double[][] imageData = MatUtil.getArrayByMat(matMap.get(bandIndex));
            Band band = dataset.GetRasterBand(bandIndex + 1);
            int totalSize = imageData.length;
            for (int index = 0; index < totalSize; index++) {
                // 参数说明： 起始x 起始y x数量(行) y数量(列) 数据类型 数组
                band.WriteRaster(0, index, tiffInfo.getWidth() * 2, 1, imageData[index]);
            }
            band.delete();
        }
        dataset.SetProjection(getProjection());
        double[] calcRet = PythonHttpUtil.calcTransform(ArrayUtils.sub(cruLatLonList, 0, 10), imageConfig.getWidth() * 2);
        dataset.SetGeoTransform(calcRet);
        dataset.delete();
    }

    private double[][] radiometricCorrectionRGB(CameraData cameraData, double[][] curImageData, int compressionChip) {
        String fileName = String.format("%s_%s_%s_%s", cameraData.getExposure_level(), cameraData.getExposure_mode(), cameraData.getExposure_time(), comBandMap.get(compressionChip));
        String gainKey = String.format("%s_%s_%s", getSatellite().getEnName(), fileName, "Gain");
        double[] gainArray = ServiceUtil.getRadiometricDataMap().get(gainKey);
        double[][] imageData = badPoint(curImageData, compressionChip);
        if (ArrayUtils.isNotEmpty(gainArray)) {
            //开始辐射校正
            String offsetKey = String.format("%s_%s_%s", getSatellite().getEnName(), fileName, "Offset");
            double[] offsetArray = ServiceUtil.getRadiometricDataMap().get(offsetKey);
            return ArrayUtils.add(ArrayUtils.muld(imageData, gainArray), offsetArray);
        }
        return adaptiveMM(imageData);
    }

    /**
     * 利用自适应矩匹配算法进行去除图像条纹
     *
     * @param imageData 图像数据
     * @return
     */
    private double[][] adaptiveMM(double[][] imageData) {
        double[] mean_column = ArrayUtils.meanCol(imageData);
        double[] std_column = ArrayUtils.stdCol(imageData);
        double[] mean_std_Wmin = slideWindow(mean_column, 50, 0);
        double[] mean_std_W = slideWindow(mean_column, 200, 0);
        double[] mean_std_Wmax = slideWindow(mean_column, mean_column.length / 4, 0);
        double D_max = ArrayUtils.max(mean_std_Wmin) + ArrayUtils.max(mean_std_W) / 2.0;
        double D_min = ArrayUtils.min(mean_std_W) + ArrayUtils.min(mean_std_Wmax) / 2.0;
        int borderWidth = mean_column.length / 4, mLength = mean_column.length, sLength = std_column.length;
        double[] mean_augmented = ArrayUtils.mergeArray(ArrayUtils.flip(ArrayUtils.sub(mean_column, 1, borderWidth + 1))
                , mean_column, ArrayUtils.flip(ArrayUtils.sub(mean_column, mLength - borderWidth - 1, mLength - 1)));
        double[] std_augmented = ArrayUtils.mergeArray(ArrayUtils.flip(ArrayUtils.sub(std_column, 1, borderWidth + 1))
                , std_column, ArrayUtils.flip(ArrayUtils.sub(std_column, sLength - borderWidth - 1, sLength - 1)));
        List<Double> mean_ref_list = new ArrayList<>(), std_ref_list = new ArrayList<>();
        for (int column = 0; column < mLength; column++) {
            double[] caclRet = null;
            if (mean_std_W[column] >= D_min && mean_std_W[column] <= D_max) {
                caclRet = calcWeightRad(200, ArrayUtils.sub(mean_augmented, column + borderWidth - 100, column + borderWidth + 100),
                        ArrayUtils.sub(std_augmented, column + borderWidth - 100, column + borderWidth + 100));

            } else if (mean_std_W[column] < D_min) {
                int win = 250;
                while (win < mLength) {
                    double caclStd = slideWindow(mean_column, win, column)[0];
                    if (caclStd >= D_min) {
                        break;
                    }
                    win += 50;
                }
                caclRet = calcWeightRad(win, ArrayUtils.sub(mean_augmented, column + borderWidth - win / 2, column + borderWidth + win / 2),
                        ArrayUtils.sub(std_augmented, column + borderWidth - win / 2, column + borderWidth + win / 2));
            } else {
                int win = 190;
                while (win > 50) {
                    double caclStd = slideWindow(mean_column, win, column)[0];
                    if (caclStd <= D_max) {
                        break;
                    }
                    win -= 50;
                }
                caclRet = calcWeightRad(win, ArrayUtils.sub(mean_augmented, column + borderWidth - win / 2, column + borderWidth + win / 2),
                        ArrayUtils.sub(std_augmented, column + borderWidth - win / 2, column + borderWidth + win / 2));
            }
            mean_ref_list.add(caclRet[0]);
            std_ref_list.add(caclRet[1]);
        }
        double[] mean_ref = mean_ref_list.stream().mapToDouble(Double::doubleValue).toArray();
        double[] std_ref = std_ref_list.stream().mapToDouble(Double::doubleValue).toArray();
        double[] coef = ArrayUtils.div(ArrayUtils.muld(ArrayUtils.newArrayD(std_column.length, 1), std_ref), std_column);
        return ArrayUtils.add(ArrayUtils.muld(ArrayUtils.subtract(imageData, mean_column), coef), ArrayUtils.muld(ArrayUtils.newArrayD(mean_column.length, 1), mean_ref));
    }


    /**
     * 计算加权系数
     *
     * @param width
     * @param mean
     * @param std
     * @return
     */
    private double[] calcWeightRad(int width, double[] mean, double[] std) {
        width = width / 2;
        List<Double> calcList = new ArrayList<>();
        for (int calcIndex = -width; calcIndex < width; calcIndex++) {
            calcList.add(Math.exp(-Math.pow(calcIndex, 2.0) / (2 * Math.pow(width, 2.0))));
        }
        double[] weight = calcList.stream().mapToDouble(Double::doubleValue).toArray();
        double[] weight_norm = ArrayUtils.div(weight, ArrayUtils.sum(weight));
        double[] ret = {
                ArrayUtils.sum(ArrayUtils.muld(mean, weight_norm)),
                ArrayUtils.sum(ArrayUtils.muld(std, weight_norm))
        };
        return ret;
    }

    /**
     * 滑窗计算列均值方差
     *
     * @param mean_column
     * @param width
     * @param column
     * @return
     */
    private double[] slideWindow(double[] mean_column, int width, int column) {
        int borderWidth = width / 2, mLength = mean_column.length, calcLength = mLength + borderWidth;
        double[] mean_augmented = ArrayUtils.mergeArray(ArrayUtils.flip(ArrayUtils.sub(mean_column, 1, borderWidth + 1))
                , mean_column, ArrayUtils.flip(ArrayUtils.sub(mean_column, mLength - borderWidth - 1, mLength - 1)));
        if (column > 0) {
            double[] ret = new double[1];
            ret[0] = ArrayUtils.std(ArrayUtils.sub(mean_augmented, column, column + width));
            return ret;
        }
        List<Double> stdList = new ArrayList<>();
        for (int index = borderWidth; index < calcLength; index++) {
            stdList.add(ArrayUtils.std(ArrayUtils.sub(mean_augmented, index - borderWidth, index + borderWidth)));
        }
        return stdList.stream().mapToDouble(Double::doubleValue).toArray();
    }

    /**
     * 图像坏点修复
     *
     * @param imageData
     * @param compressionChip
     * @return
     */
    private double[][] badPoint(double[][] imageData, int compressionChip) {
        int rows = imageData.length, columns = imageData[0].length;
        List<int[]> calcPoints = comPointMap.get(compressionChip);
        if (CollectionUtil.isNotEmpty(calcPoints)) {
            for (int[] value : calcPoints) {
                int column = value[0], start_row = value[1];
                while (start_row < rows) {
                    int win_start_row = ArrayUtils.max(0, start_row - 1),
                            win_end_row = ArrayUtils.min(start_row + 1, rows),
                            win_start_column = ArrayUtils.max(0, column - 1),
                            win_end_column = ArrayUtils.min(column + 1, columns);
                    double menaVal = ArrayUtils.mean(ArrayUtils.getArrayByColRow(imageData, win_start_row, win_end_row, win_start_column, win_end_column));
                    imageData[start_row][column] = (int) menaVal;
                    start_row += 2;
                }
            }
        }
        return imageData;
    }


    /**
     * 计算标准影像四至点和中心点的经纬度信息
     *
     * @param orbitCacheData
     */
    private BigDecimal[] calcCornersMix(AssistCacheData orbitCacheData, int line, Map<BigDecimal, GnssData> gnssDataMap, Map<BigDecimal, SensorData> sensorADataMap, Map<BigDecimal, SensorData> sensorBDataMap) {
        int width = imageConfig.getWidth();
        int halfWidth = width / 2;
        int[][] coordinates = {{0, line}, {width, line}, {width, line + width},
                {0, line + width}, {halfWidth, line + halfWidth}};
        BigDecimal altitude = new BigDecimal(1);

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

    private CameraData generateXmlAndShp(AssistCacheData orbitCacheData, BandCacheInfo bandInfo, int caclPointIndex) {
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

        Map<BigDecimal, GnssData> gnssDataMap = orbitCacheData.getGnssDataList().stream()
                .collect(Collectors.toMap(GnssData::getImageTime, Function.identity(), (key1, key2) -> key2));
        Map<BigDecimal, SensorData> sensorADataMap = orbitCacheData.getSensorADataList().stream()
                .collect(Collectors.toMap(SensorData::getImageTime, Function.identity(), (key1, key2) -> key2));
        Map<BigDecimal, SensorData> sensorBDataMap = orbitCacheData.getSensorBDataList().stream()
                .collect(Collectors.toMap(SensorData::getImageTime, Function.identity(), (key1, key2) -> key2));
        Map<BigDecimal, AttitudeData> attitudeDataMap = orbitCacheData.getAttitudeDataList().stream()
                .collect(Collectors.toMap(AttitudeData::getImageTime, Function.identity(), (key1, key2) -> key2));

        BigDecimal[] latLonList = calcCornersMix(orbitCacheData, caclPointIndex, gnssDataMap, sensorADataMap, sensorBDataMap);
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
        cruLatLonList = latLonList;

        Integer centerIndex = caclPointIndex + imageConfig.getHeight() / 2;
        CameraData centerCam = orbitCacheData.getCameraDataList().get(centerIndex);
        centerCam.calcImageTime();
        LocalDateTime imageTime = DateUtil.toLocalDateTime(centerCam.getUtcTime().longValue() * 1000);
        GnssData centerGnss = GeometryUtil.getNearData(centerCam.getImageTimestamp(), gnssDataMap);
//        imageTime.plusHours(8);
        data.setProduceTime(imageTime.toString());
        data.setImagingTime(data.getProduceTime());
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
        SensorData centerASensor = GeometryUtil.getNearData(centerCam.getImageTimestamp(), sensorADataMap);
        sensorList.add(AssistSensorData.builder().starSensor("A")
                .Q4(centerASensor.getSensor_q4().toString())
                .Q1(centerASensor.getSensor_q1().toString())
                .Q2(centerASensor.getSensor_q2().toString())
                .Q3(centerASensor.getSensor_q3().toString()).build());
        SensorData centerBSensor = GeometryUtil.getNearData(centerCam.getImageTimestamp(), sensorBDataMap);
        sensorList.add(AssistSensorData.builder().starSensor("B")
                .Q4(centerBSensor.getSensor_q4().toString())
                .Q1(centerBSensor.getSensor_q1().toString())
                .Q2(centerBSensor.getSensor_q2().toString())
                .Q3(centerBSensor.getSensor_q3().toString()).build());

        AttitudeData centerAtt = GeometryUtil.getNearData(centerCam.getImageTimestamp(), attitudeDataMap);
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
//        writeTiffInfo(bandInfo.getTiffPath(), latLonList);
//        asyncSendOrderly(new ReleaseGeoInfo(getSatellite().getId(), bandInfo.getTiffPath(), absolutePath));
        return centerCam;
    }

    private CameraData analyzeCameraAssist(String data, CameraData preCameraData) {
        Hn02CameraData excelData = Hn02CameraData.builder()
                .work_mode(String.format("%sH", data.substring(4 * 2, 5 * 2)))
                .frame_count(transInt(data.substring(5 * 2, 7 * 2)))
                .row_count(transInt(data.substring(7 * 2, 11 * 2)))
                .exposure_level(transInt(data.substring(11 * 2, 12 * 2)))
                .exposure_mode(String.format("%sH", data.substring(12 * 2, 13 * 2)))
                .exposure_time(transInt(data.substring(13 * 2, 15 * 2)) + "0")
                .analog_gain(String.format("%sH", data.substring(15 * 2, 16 * 2)))
                .digital_gain(transInt(data.substring(16 * 2, 17 * 2)))
                .row_start_position(transLong(data.substring(17 * 2, 19 * 2)))
                .column_start_position(transLong(data.substring(19 * 2, 21 * 2)))
                .pulse_image_diff(transLong(data.substring(21 * 2, 25 * 2)))
                .pulse_count(transLong(data.substring(25 * 2, 27 * 2)))
                .timestamp_broadcast(String.valueOf(BigDecimalUtil.add(transBitInt(data.substring(27 * 2, 31 * 2)), BigDecimalUtil.divide(transToBigDecimal(data.substring(31 * 2, 33 * 2)), new BigDecimal(1000)))))
                .output_content(String.format("%sH", data.substring(33 * 2, 34 * 2)))
                .prestore_parameter(transLong(data.substring(34 * 2, 35 * 2)))
                .temperature_sensor(transLong(data.substring(35 * 2, 36 * 2)))
                .dark_level(String.format("%sH", data.substring(36 * 2, 38 * 2)))
                .bad_point_correction(String.format("%sH", data.substring(38 * 2, 39 * 2)))
                .uniformity_correction(String.format("%sH", data.substring(39 * 2, 40 * 2)))
                .white_balance_correction(String.format("%sH", data.substring(40 * 2, 41 * 2)))
                .data_output_mode(String.format("%sH", data.substring(41 * 2, 42 * 2)))
                .compression_mode(String.format("%sH", data.substring(43 * 2, 44 * 2)))
                .compression_ratio(String.format("%sH", data.substring(44 * 2, 45 * 2)))
                .focus_count(transLong(data.substring(45 * 2, 46 * 2)))
                .focus_step(transLong(data.substring(47 * 2, 48 * 2)))
                .focus_direction(String.format("%sH", data.substring(46 * 2, 47 * 2)))
                .build();


        CameraData cameraData = CameraData.builder()
                .work_mode("push")
                .packageID(excelData.getRow_count())
                .pulse_count(transLong(data.substring(21 * 2, 25 * 2)))
                .exposure_level(excelData.getExposure_level())
                .exposure_mode(excelData.getExposure_mode())
                .exposure_time(excelData.getExposure_time())
                .timestamp_broadcast(BigDecimalUtil.add(transBitInt(data.substring(27 * 2, 31 * 2)), BigDecimalUtil.divide(transToBigDecimal(data.substring(31 * 2, 33 * 2)), new BigDecimal(1000))))
                .build();
        String checkCarmKey = "camera_" + cameraData.getPackageID();
        if (assistMarkMap.containsKey(checkCarmKey)) {
            return null;
        }
        assistMarkMap.put(checkCarmKey, true);
        cameraData.setSatellite(SatelliteEnum.HN02);
        if (ObjectUtil.isEmpty(lastCameraTimestamp)) {
            lastCameraTimestamp = cameraData.getTimestamp_broadcast();
            cameraData.calcImageTime();
            orbitGroup = LocalDateTimeUtil.format(DateUtil.toLocalDateTime(cameraData.getUtcTime().longValue() * 1000), "yyyyMMdd_HHmmss");
            assistCacheDataMap.put(orbitGroup, new AssistCacheData());
        }
        String lastOrbitGroup = orbitGroup;
        if (isCompleteOrbit(cameraData)) {
            initCompressionChip();
            //清除剩余的相机数据
            imageKeyMap.keySet().forEach(checkKey -> {
                //波段完整的情况下
                if (imageKeyMap.get(checkKey).size() == 4) {
                    startProductXml(checkKey, imageKeyMap.get(checkKey));
                }
            });
            imageKeyMap.clear();
            assistCacheDataMap.remove(lastOrbitGroup);
        }
        pushDataToExecl(excelData);
        if (Long.parseLong(excelData.getRow_count()) % 2 == 0) {
            return null;
        }
        getCacheData().getCameraDataList().add(cameraData);
        return cameraData;
    }

    private AssistCacheData getCacheData() {
        return assistCacheDataMap.get(orbitGroup);
    }

    private void init() {
        ServiceUtil.loadOpencv();
        String val = "{\"width\":3960,\"height\":3960,\"tiffNameFormat\":\"%s_%s.tif\",\"repeatHeight\":396}";
        this.imageConfig = JacksonUtil.parseObject(val, ImageConfig.class);
        TEMP_PATH = ServiceUtil.instance.tempPath + File.separator + new File(fileInfo.getOutPath()).getName();
        TEMP_PATH_FMT = TEMP_PATH + File.separator + "%s" + File.separator + "%05d.%s";
        FileUtils.checkFolder(TEMP_PATH + File.separator + 0);
        FileUtils.checkFolder(TEMP_PATH + File.separator + 1);
        FileUtils.checkFolder(TEMP_PATH + File.separator + 2);
        FileUtils.checkFolder(TEMP_PATH + File.separator + 3);
        oDriver = gdal.GetDriverByName("GTiff");

        VIDEO_OUT_PATH = fileInfo.getOutPath() + File.separator + "Video";
        FileUtils.checkFolder(VIDEO_OUT_PATH);
        imageModel.forEach((k, v) -> {
            wordkModel.forEach((k1, v1) -> {
                zipModel.forEach((k2, v2) -> {
                    String key = k.concat(k1).concat(k2),
                            desc = v.concat("_").concat(v1).concat("_").concat(v2);
                    dataCount.put(key, 0);
                    dataCountDesc.put(key, desc);
                });
            });
        });
        this.imageConfig.setOutPath(fileInfo.getOutPath());
        //62
        SPLIT_SIZE = imageConfig.getHeight() / 64 + 1;
        REPEAT_SPLIT_SIZE = imageConfig.getHeight() - imageConfig.getRepeatHeight();
        compressionChipList = Arrays.asList(compressionChip1, compressionChip2, compressionChip3, compressionChip0);
        initCompressionChip();
        comPointMap.put(compressionChip3, Arrays.asList(ArrayUtils.array(52, 1), ArrayUtils.array(2677, 0)));
        comPointMap.put(compressionChip2, Arrays.asList(ArrayUtils.array(121, 0), ArrayUtils.array(2467, 1)));
        comPointMap.put(compressionChip1, Arrays.asList(ArrayUtils.array(0, 0)));
        comPointMap.put(compressionChip0, Arrays.asList(ArrayUtils.array(2597, 0)));
    }

    private void initCompressionChip() {
        compressionChipList.forEach(compressionChip -> {
            hexDataMap.put(compressionChip, new ArrayList<>());
            imageAreaBuffMap.put(compressionChip, new StringBuilder());
            imageCountMap.put(compressionChip, 0);
            cacheImageDataMap.put(compressionChip, new ArrayList<>());
        });
    }

}

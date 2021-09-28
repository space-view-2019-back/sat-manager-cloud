 package com.ht.cloud.util;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.apache.commons.lang3.StringUtils;
import org.gdal.gdal.Band;
import org.gdal.gdal.Dataset;
import org.gdal.gdal.gdal;
import org.gdal.gdalconst.gdalconst;
import org.locationtech.jts.geom.Polygon;
import org.springframework.data.annotation.Transient;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import com.ht.cloud.bo.AssistCacheData;
import com.ht.cloud.bo.AssistXmlData;
import com.ht.cloud.bo.AttitudeData;
import com.ht.cloud.bo.BandDataInfo;
import com.ht.cloud.bo.BandTiffInfo;
import com.ht.cloud.bo.BaseData;
import com.ht.cloud.bo.CameraData;
import com.ht.cloud.bo.GnssData;
import com.ht.cloud.bo.ImageConfig;
import com.ht.cloud.bo.SensorAData;
import com.ht.cloud.bo.SensorBData;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.ClassUtil;
import cn.hutool.core.util.NumberUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class XmuUtil {
    
    private ImageConfig imageConfig;
    
    private  int bandArray[] = {1,2,3,4,5,6,7,8};
    
    private  String cacheHexData = null, fileName = null;
    
    //波段号,存储每个数据包的波段数据
    private  Map<Integer,BandDataInfo> bandDataMap = new HashMap<>();
    
    private  Map<Class<?>,FileInfo> classTimeMap = new HashMap<>();
    
    
    private   AssistCacheData assistCacheData;
    
    //辅助文件的引用
    private  Map<String,File> assFileMap = new HashMap<>();
    
    private  int ASSIST_DATA_LENGTH= 95*4,ASSIST_DATA_COMPLENT_LENGTH = 44*12*2;
    
    
    private  boolean isStartHandler = false;
    
    private  StringBuffer satAssistBuffer = new StringBuffer();
    
    
    private  org.gdal.gdal.Driver oDriver;
    
    public  void startParse(String filePath) {
        String syncHeader = "00fa00f30034";
        
        File dataFile = FileUtil.file(filePath);
        if(!dataFile.exists()) {
            log.info("{} 不存在",dataFile);
            return;
        }
        String[] fileNameArray = dataFile.getName().split("_");
        String comsStr = fileNameArray[8],coms=null;
        /*工作模式文件名校验*/
        if("01".equals(comsStr) || "11".equals(comsStr)) {
            coms = "01";
        }else if("02".equals(comsStr) || "12".equals(comsStr)) {
            coms = "02";
        }else {
            log.error("comsStr错误！！！{}",comsStr);
            return;
        }
        fileName = String.format(imageConfig.getFileNameFormat(),Integer.valueOf(coms),(fileNameArray[1] + fileNameArray[2] + fileNameArray[3]),(fileNameArray[4] + fileNameArray[5] + fileNameArray[6]),comsStr);
        int byteIndex = 0;
        InputStream in = null;
        try {
            log.info("{} 开始解析",dataFile);
            // 一次读多个字节
            byte[] byteContent = new byte[2048];
            in = new FileInputStream(dataFile);
            while((byteIndex = in.read(byteContent)) != -1) {
                String hexData =  cacheHexData;
                /* 有缓存数据，需拼接*/
                if(StringUtils.isNotEmpty(hexData)) {
                    hexData = hexData.concat(new String(HexUtil.encodeHex(byteContent)));
                }else {
                    hexData = new String(HexUtil.encodeHex(byteContent));
                }
                /*匹配辅助文件开始的位置*/
                int headerIndex = hexData.indexOf(syncHeader);
                if(headerIndex == -1) {
                    continue;
                }
                hexData =  hexData.substring(headerIndex);
//                pushLog(hexData);
                //不足辅助文件长度,追加读取内容
                if(hexData.length() < ASSIST_DATA_LENGTH) {
                    in.read(new byte[ASSIST_DATA_LENGTH - hexData.length()]);
                    hexData = hexData += new String(HexUtil.encodeHex(byteContent));
                }
                /*移除高位无效数据*/
                String assHexData = transToNormalHex(StrUtil.subWithLength(hexData, 0, ASSIST_DATA_LENGTH), 4, 2);
                //相机辅助数据 50字节*2+转发整星辅助数据 44字节*2 + 谱段号 1字节*2
                handlerAssistData(assHexData);
//                log.info("ass hex==>>{}",assHexData);
//                log.info("band hex==>>{}",StrUtil.subWithLength(assHexData, 94 * 2, 2));
                /*先缓存波段数据*/
                handlerBandData(in,StrUtil.subWithLength(assHexData, 94 * 2, 2),StrUtil.subWithLength(hexData, ASSIST_DATA_LENGTH,hexData.length()-380));
                /*辅助数据完整，开始处理波段数据*/
                if (satAssistBuffer.length() == ASSIST_DATA_COMPLENT_LENGTH) {
                    // 拿去到当前缓存的波段数据
                    for (Integer cacheBand : bandDataMap.keySet()) {
                        BandDataInfo bandDataInfo = bandDataMap.get(cacheBand);
                        if (StringUtils.isNotBlank(bandDataInfo.getContent())) {
                            generateTiff(bandDataInfo);
                        }
                    }
                    
                    // 这里需要做对应的缓存辅助信息重置
                    BandDataInfo validateBandData = bandDataMap.get(1);
                    if (validateBandData.getWaitClearCache()) {
                        try {
                            generateTiffXml(validateBandData);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                        resetAssistCacheData(validateBandData);
                        for (Integer cacheBand : bandDataMap.keySet()) {
                            bandDataMap.get(cacheBand).setWaitClearCache(false);
                        }
                    }
                    satAssistBuffer = new StringBuffer();
                }
                
            }
        } catch (Exception e1) {
            e1.printStackTrace();
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (IOException e1) {
                }
            }
        }
        
        for (Integer band: bandArray) {
            bandDataMap.get(band).getDataset().delete();
        }
        oDriver.delete();
        //最后一个不完整，需要移除
        File removeFile = new File(bandDataMap.get(1).getTiffInfo().getTiffFolder());
        removeFile.delete();  
    }
    
    public void init() {
        gdal.AllRegister();
        gdal.SetConfigOption("GDAL_FILENAME_IS_UTF8","YES");       
        oDriver = gdal.GetDriverByName( "GTiff");
        if (oDriver == null) {
            log.error(" GTiff驱动不可用！");
            return;
        }
//        DEnumerate dbEnum = ServiceUtil.getEnumerateService().lambdaQuery().eq(DEnumerate::getLabel, "xmu_cfg").one();
//        this.imageConfig =JacksonUtil.parseObject(dbEnum.getValue(), ImageConfig.class);
        String val = "{\"width\":5056,\"height\":5056,\"repeatHeight\":1264,\"outPath\":\"G:/out/ppx/\",\"fileNameFormat\":\"XMU_MSS%s_%s_%s_%s\",\"tiffNameFormat\":\"%s_B0%s_%03d.tif\",\"swidth\":2528,\"srepeatHeight\":632,\"sheight\":2528}";
        this.imageConfig =JacksonUtil.parseObject(val, ImageConfig.class);
        reseBand();
    }

    public static  void main(String[] args) throws Exception {
        String filePath = "G:\\share\\XMU_2021_06_14_11_35_46_ZW\\XMU_2021_06_14_11_35_46_ZW_01_16.dec",syncHeader = "00fa00f30034";
//        startParse(filePath);
//        ImageConfig cfg = new ImageConfig();
//        cfg.setSHeight(2528);
//        cfg.setSWidth(2528);
//        cfg.setSRepeatHeight(632);
//        
//        cfg.setHeight(5056);
//        cfg.setWidth(5056);
//        cfg.setRepeatHeight(1264);
//        
//        cfg.setOutPath("G:/out/ppx/");
//        cfg.setFileNameFormat("XMU_MSS%s_%s_%s_%s");
//        cfg.setTiffNameFormat("%s_B0%s_%03d.tif");
//        System.out.println(JacksonUtil.toJsonString(cfg));
//        
        
        
        XmuUtil util = new XmuUtil();
        util.init();
        util.startParse(filePath);
    }
    
    
    private  void handlerBandData(InputStream in,String bandHex,String hexData) throws Exception {
        if(!isStartHandler) return;
        Integer band = Integer.valueOf(bandHex, 16);
        if(bandDataMap.get(band) == null) {
            log.info("run->>{}",band);
        }
        int bandByteSize = 0;
        /*B01-B06*/
        if(band >= 1 && band <= 6) {
            bandByteSize = 5056 * 2;
        /*B07-B08*/
        }else if(band >= 7 && band <= 8) {
            bandByteSize = 2528 * 2;
        }else {
            log.error("波段错误！！！{}",band);
            return;
        }
        int subIndex  = bandByteSize - hexData.length()/2;
        //计算剩余需要追加的字节数####
        byte[] byteContent = new byte[subIndex];
        in.read(byteContent);
        /*这里得到的是波段数据*/
        hexData = hexData += new String(HexUtil.encodeHex(byteContent));
//        log.info("befor band {} # hexData size{} ,band data size",band,hexData.length(),bandDataMap.get(band).getContent().length());
        bandDataMap.get(band).getContent().append(hexData);
//        log.info("after band {} # hexData size{} ,band data size",band,hexData.length(),bandDataMap.get(band).getContent().length());
        /*如果符合波段号，继续拿波段数据*/
        byte[] cacheByteContent = new byte[2];
        in.read(cacheByteContent);
        cacheHexData = new String(HexUtil.encodeHex(cacheByteContent));
        if(isBand(cacheHexData)) {
//            log.info("cacheHexData=>>{}",cacheHexData);
            handlerBandData(in, cacheHexData, StringUtils.EMPTY);
        }
    }

    private  boolean isBand(String bandStr) {
        Pattern p = Pattern.compile("000[1-8]");
        Matcher m = p.matcher(bandStr);
        return m.matches();
    }
    
    private  void checkFolder(String folder) {
        File file = new File(folder);
        if(!file.exists()) {
           file.mkdirs();
        }
    }
    
    private  Dataset getDataset(BandDataInfo bandDataInfo) {
        Dataset dataset = null;
        if(null == bandDataInfo.getDataset()) {
            String tiffName = String.format(imageConfig.getTiffNameFormat(), fileName,bandDataInfo.getBand(),bandDataInfo.getImageCount());
            bandDataInfo.getTiffInfo().setTiffName(tiffName);
            String folder = tiffName.substring(0, 25) + String.format("%03d", bandDataInfo.getImageCount());
            bandDataInfo.getTiffInfo().setTiffFolder(imageConfig.getOutPath()+folder);
            checkFolder(bandDataInfo.getTiffInfo().getTiffFolder());
            dataset = oDriver.Create(bandDataInfo.getTiffInfo().getTiffPath(), bandDataInfo.getTiffInfo().getWidth(), bandDataInfo.getTiffInfo().getHeight(), 1, gdalconst.GDT_Int16);
            bandDataInfo.setDataset(dataset);
        }else {
            dataset = bandDataInfo.getDataset();
        }
        return dataset;
    }
    
    private  void writeRaster(Dataset dataset,String bandContent,BandDataInfo bandDataInfo) {
        Band band = dataset.GetRasterBand(1);// 波段 (色彩)
        int[] arr = HexUtil.hexToInts(bandContent);
        // 参数说明： 起始x 起始y x数量(行) y数量(列) 数据类型 数组
        band.WriteRaster(0, bandDataInfo.getRow(),bandDataInfo.getTiffInfo().getWidth(), 1, arr);
    }
    
    private  void generateTiff(BandDataInfo bandDataInfo) {
        int totalIndex =  bandDataInfo.getBandRow();
        for (int index = 0; index < totalIndex; index++) {
            String bandContent = bandDataInfo.getBandContent();
            writeRaster(getDataset(bandDataInfo),bandContent, bandDataInfo);
            /*达到需要分幅的行数*/
            if(bandDataInfo.getRow() >= bandDataInfo.getStartCacheRow()) {
                if(null == bandDataInfo.getCopyBandData()) {
                    bandDataInfo.newTiff();
                }
                writeRaster(getDataset(bandDataInfo.getCopyBandData()),bandContent, bandDataInfo.getCopyBandData());
            }
//          //超高需要新起图片
            if(bandDataInfo.getRow() >= bandDataInfo.getTiffInfo().getHeight()-1) {
                bandDataInfo.clearDataset();
                BandDataInfo copyBandData =  bandDataInfo.getCopyBandData();
                copyBandData.setOldBandData(bandDataInfo);
                copyBandData.setContent(bandDataInfo.getContent());
                copyBandData.setWaitClearCache(true);
                bandDataMap.put(bandDataInfo.getBand(), copyBandData);
                generateTiff(copyBandData);
                return;
            }
        }
//        dataset.delete();
//        oDriver.delete();
    }
    
    private  void resetAssistCacheData(BandDataInfo bandDataInfo) {
        removeListElement(assistCacheData.getAttitudeDataList(), bandDataInfo.getStartCacheRow()/3);
        removeListElement(assistCacheData.getSensorADataList(), bandDataInfo.getStartCacheRow()/3);
        removeListElement(assistCacheData.getCameraDataList(), bandDataInfo.getStartCacheRow());
        removeListElement(assistCacheData.getGnssDataList(), bandDataInfo.getStartCacheRow()/12);
    }
    
    private  void removeListElement(List<?> list,Integer endIndex) {
        for (int index = 0; index < endIndex; index++) {
            list.remove(0);
        }
    }
    
    
    public  String ECEFtoWGS84(double x, double y, double z) {
        double a, b, c, d;
        double longitude;// 经度
        double latitude;// 纬度
        double altitude;// 海拔高度
        double p, q;
        double N;
        a = 6378137.0;
        b = 6356752.31424518;
        c = Math.sqrt(((a * a) - (b * b)) / (a * a));
        d = Math.sqrt(((a * a) - (b * b)) / (b * b));
        p = Math.sqrt((x * x) + (y * y));
        q = Math.atan2((z * a), (p * b));
        longitude = Math.atan2(y, x);
        latitude =
            Math.atan2((z + (d * d) * b * Math.pow(Math.sin(q), 3)), (p - (c * c) * a * Math.pow(Math.cos(q), 3)));
        N = a / Math.sqrt(1 - ((c * c) * Math.pow(Math.sin(latitude), 2)));
        altitude = (p / Math.cos(latitude)) - N;
        longitude = longitude * 180.0 / Math.PI;
        latitude = latitude * 180.0 / Math.PI;
        return longitude + "," + latitude + "," + altitude;
    }
    
    private  void generateTiffXml(BandDataInfo bandDataInfo) throws Exception {
        AssistXmlData data = new AssistXmlData();
        data.initXmu();
        String folder = bandDataInfo.getOldBandData().getTiffInfo().getTiffFolder();
        data.setXmlName(folder.substring(folder.lastIndexOf("/")+1).concat(".xml"));
        data.setReceiveStation(data.getXmlName().substring(data.getXmlName().lastIndexOf("_")+1));
        data.setFrameIndexofTask(String.valueOf(bandDataInfo.getOldBandData().getImageCount()-1));
        data.setImageName(bandDataInfo.getOldBandData().getTiffInfo().getTiffName());
        data.setProductID(data.getImageName().substring(data.getImageName().indexOf(".")+1));
        
        Integer centerIndex = bandDataInfo.getTiffInfo().getHeight()/2;
        
        CameraData centerCam = assistCacheData.getCameraDataList().get(centerIndex);
        LocalDateTime imageTime = DateUtil.toLocalDateTime(centerCam.getImageTimestamp().longValue());
        data.setImageName(DateUtil.format(imageTime, "yyyy-MM-dd'T'HH:mm:ss"));
        imageTime.plusHours(8);
        data.setProduceTime(DateUtil.format(imageTime, "yyyy-MM-dd'T'HH:mm:ss"));
       
        GnssData centerGnss = assistCacheData.getGnssDataList().get(centerIndex/12);
        data.setSatelliteX(centerGnss.getSatelliteX());
        data.setSatelliteY(centerGnss.getSatelliteY());
        data.setSatelliteZ(centerGnss.getSatelliteZ());
        data.setSatelliteVelX(centerGnss.getSatelliteVelX());
        data.setSatelliteVelY(centerGnss.getSatelliteVelY());
        data.setSatelliteVelZ(centerGnss.getSatelliteVelZ());
        String[] satInfo = ECEFtoWGS84(Double.valueOf(data.getSatelliteX()), Double.valueOf(data.getSatelliteY()),Double.valueOf(data.getSatelliteZ())).split(",");
        data.setSatelliteLat(satInfo[1]);
        data.setSatelliteLon(satInfo[0]);
        data.setSatelliteAlt(satInfo[2]);
        data.setSemimajorAxis(centerGnss.getSemimajor_axis());
        data.setEccentricity(centerGnss.getEccentricity());
        data.setInclination(centerGnss.getInclination());
        data.setRAAN(centerGnss.getAscending_node());
        data.setArgumentofPeriapsis(centerGnss.getArgument_perigee());
        data.setMeanAnomaly(centerGnss.getMean_anomaly());
        data.setCenterLatitude(NumberUtil.add(centerGnss.getImageL_latitude(),centerGnss.getImageR_latitude()).divide(new BigDecimal(2)).toString());
        data.setCenterLongitude(NumberUtil.add(centerGnss.getImageL_longitude(),centerGnss.getImageR_longitude()).divide(new BigDecimal(2)).toString());
        
        AttitudeData centerAtt = assistCacheData.getAttitudeDataList().get(centerIndex/3);
        data.setRoll(centerAtt.getRoll());
        data.setPitch(centerAtt.getPitch());
        data.setYaw(centerAtt.getYaw());
      
        SensorAData centerSensorA = assistCacheData.getSensorADataList().get(centerIndex/3);
        data.setQ4(centerSensorA.getSensorA_q4());
        data.setQ1(centerSensorA.getSensorA_q1());
        data.setQ2(centerSensorA.getSensorA_q2());
        data.setQ3(centerSensorA.getSensorA_q3());
        
        
        GnssData firstGnss = assistCacheData.getGnssDataList().get(0);
        data.setUpperLeftLatitude(firstGnss.getImageL_latitude());
        data.setUpperLeftLongitude(firstGnss.getImageL_longitude());
        data.setUpperRightLatitude(firstGnss.getImageR_latitude());
        data.setUpperRightLongitude(firstGnss.getImageR_longitude());
        
        GnssData lastGnss = assistCacheData.getGnssDataList().get(assistCacheData.getGnssDataList().size()-1);
        data.setLowerLeftLatitude(lastGnss.getImageL_latitude());
        data.setLowerLeftLongitude(lastGnss.getImageL_longitude());
        data.setLowerRightLatitude(lastGnss.getImageR_latitude());
        data.setLowerRightLongitude(lastGnss.getImageR_longitude());
        
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder db = factory.newDocumentBuilder();
        Document document = db.newDocument();
        // 不显示standalone="no"
        document.setXmlStandalone(true);
        Element metadata = document.createElement("metadata");
        Field[] fields = data.getClass().getDeclaredFields();
        for (Field field : fields) {
            if (null == field.getAnnotation(Transient.class)) {
                field.setAccessible(true);
                Element name = document.createElement(field.getName());
                name.setTextContent("" + field.get(data));
                metadata.appendChild(name);
            }
        }
        // 将bookstore节点（已包含book）添加到dom树中
        document.appendChild(metadata);
        // 创建TransformerFactory对象
        TransformerFactory tff = TransformerFactory.newInstance();
        // 创建 Transformer对象
        Transformer tf = tff.newTransformer();
        // 输出内容是否使用换行
        tf.setOutputProperty(OutputKeys.INDENT, "yes");
        // 创建xml文件并写入内容
        log.info("写入xml文件{}",data.getXmlName());
        tf.transform(new DOMSource(document), new StreamResult(new File(folder.concat("/").concat(data.getXmlName()))));
        
        ShapeFileWriterUtils.writePointData(folder.concat("/").concat(data.getXmlName().replaceAll(".xml",".shp")),
            Polygon.class,
            //Polygon信息
            Double.valueOf(data.getUpperLeftLongitude()), Double.valueOf(data.getUpperLeftLatitude()),
            Double.valueOf(data.getUpperRightLongitude()), Double.valueOf(data.getUpperRightLatitude()),
            Double.valueOf(data.getLowerLeftLongitude()), Double.valueOf(data.getLowerLeftLatitude()),
            Double.valueOf(data.getLowerRightLongitude()), Double.valueOf(data.getLowerRightLatitude()),
            Double.valueOf(data.getUpperLeftLongitude()), Double.valueOf(data.getUpperLeftLatitude()));
    }
    
    private  void handlerAssistData(String hexData) {
       String cameraAssistData  = StrUtil.subWithLength(hexData, 0,100), satAssData = StrUtil.subWithLength(hexData, 100,88); 
       CameraData cameraData  = generateCameraFile(cameraAssistData);
       if(!isStartHandler) {
           return;
       }
//       validateCreateFolder(cameraData,classTimeMap.get(CameraData.class));
       satAssistBuffer.append(satAssData);
       /*辅助数据完整，开始处理*/
       if(satAssistBuffer.length() == ASSIST_DATA_COMPLENT_LENGTH) {
           boolean isLeft = "0B".equals(cameraData.getWork_mode());
           /* 处理辅助数据信息,并标记当前的谱段的拍摄时间*/
           handlerSatelliteAssistData(isLeft);
       }
    }
    
    
    private  void reseBand() {
        for (Integer band: bandArray) {
            BandDataInfo bandDataInfo = new BandDataInfo(band);
//            BandTiffInfo bandTiffInfo = band > 6 ? new BandTiffInfo(2528, 2528, 632):new BandTiffInfo(5056, 5056, 1264);
            BandTiffInfo bandTiffInfo = band > 6 ? new BandTiffInfo(imageConfig.getSWidth(), imageConfig.getSHeight(), imageConfig.getSRepeatHeight()):new BandTiffInfo(imageConfig.getWidth(), imageConfig.getHeight(), imageConfig.getRepeatHeight());
            bandDataInfo.setTiffInfo(bandTiffInfo);
            bandDataMap.put(band, bandDataInfo);
        }
    } 
    private  void handlerSatelliteAssistData(boolean isLeft) {
        String hexData = satAssistBuffer.toString();
        generateAttitudeFile(hexData);
        generateGnssFile(hexData);
        generateSensorFile(hexData);
    }
    
    private  File getFile(String fileName,BaseData data) {
        File curFile = assFileMap.get(fileName);
        if(curFile == null) {
            curFile = new File(imageConfig.getOutPath().concat(classTimeMap.get(data.getClass()).getFolder()).concat(fileName));
            assFileMap.put(fileName, curFile);
            if(!curFile.exists()) {
                String fileHeader = getTextHeaderByEntity(data);
                BufferedWriter output;
                try {
                    output = new BufferedWriter(new FileWriter(curFile, true));
                    output.write(fileHeader);
                    output.flush();
                    output.close();
                } catch (Exception e) {
                    log.info("写入文件头部错误！！！！",e);
                }
               
            }
        }
        return curFile;
    }
    
    private  GnssData generateGnssFile(String hexData) {
        GnssData data = generateGnssData(hexData);
        assistCacheData.getGnssDataList().add(data);
//        validateCreateFolder(data, classTimeMap.get(GnssData.class));
//        File curFile =  getFile(String.format(ASSIST_NAME_FORMAT,fileName,getFileIndex(data),"Gnss"), data);
//        pushDataToFile(curFile,"checkKey", data);
        return data;
    }
    
    private  GnssData generateGnssData(String hexData) {
        GnssData data = new GnssData();
        try {
            data.setCameraR_pushT(Long.valueOf(StrUtil.subWithLength(hexData, 7*2,4*2), 16).toString());
            data.setCameraL_pushT(Long.valueOf(StrUtil.subWithLength(hexData, 11*2,4*2), 16).toString());
            data.setUTC_total_second(Long.valueOf(StrUtil.subWithLength(hexData, 15*2,4*2), 16).toString());
            data.setUTC_total_ms(Long.valueOf(StrUtil.subWithLength(hexData, 19*2,2*2), 16).toString());
            data.setCheckKey(data.getUTC_total_second().concat(data.getUTC_total_ms()));
            data.setSatelliteX(transToFloat(StrUtil.subWithLength(hexData, 21*2,4*2)).toString());
            data.setSatelliteY(transToFloat(StrUtil.subWithLength(hexData, 25*2,4*2)).toString());
            data.setSatelliteZ(transToFloat(StrUtil.subWithLength(hexData, 29*2,4*2)).toString());
            data.setSatelliteVelX(transToFloat(StrUtil.subWithLength(hexData, 33*2,4*2)).toString());
            data.setSatelliteVelY(transToFloat(StrUtil.subWithLength(hexData, 37*2,4*2)).toString());
            data.setSatelliteVelZ(transToFloat(StrUtil.subWithLength(hexData, 41*2,4*2)).toString());
            data.setSemimajor_axis(transToFloat(StrUtil.subWithLength(hexData, 45*2,4*2)).toString());
            data.setEccentricity(transToFloat(StrUtil.subWithLength(hexData, 49*2,4*2)).toString());
            data.setInclination(transToFloat(StrUtil.subWithLength(hexData, 53*2,4*2)).toString());
            data.setAscending_node(transToFloat(StrUtil.subWithLength(hexData, 57*2,4*2)).toString());
            data.setArgument_perigee(transToFloat(StrUtil.subWithLength(hexData, 61*2,4*2)).toString());
            data.setMean_anomaly(transToFloat(StrUtil.subWithLength(hexData, 65*2,4*2)).toString());
            data.setPosition_type(HexUtil.hex2Bin(StrUtil.subWithLength(hexData, 69*2,1*2)));
            data.setImageR_longitude(transToFloat(StrUtil.subWithLength(hexData, 430*2,4*2)).toString());
            data.setImageR_latitude(transToFloat(StrUtil.subWithLength(hexData, 434*2,4*2)).toString());
            data.setImageL_longitude(transToFloat(StrUtil.subWithLength(hexData, 438*2,4*2)).toString());
            data.setImageL_latitude(transToFloat(StrUtil.subWithLength(hexData, 442*2,4*2)).toString());
        }catch (Exception e) {
            log.error("Exception generateGnssData :{}",hexData);
        }
        return data;
    }

    private  boolean pushLog(String sendData) {
        try {
            File file = new File("G:\\out\\insert-log.txt");
            BufferedWriter output = new BufferedWriter(new FileWriter(file, true));
            log.info("write to txt....");
            output.write(sendData);
            output.write("\r\n");// 换行
            output.flush();
            output.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return true;
    }
    
    private  Map<String,Set<String>> fileContentCheckMap = new HashMap<>();
    private  void pushDataToFile(File file,String checkFiled,Object ... objs ) {
        if(null == objs || objs.length == 0) {
            log.error("objs is empty!!!!!!!!");
            return;
        }
        try {
            if(StringUtils.isNotEmpty(checkFiled)) {
                Object checkObj = objs[0];
                Field field = ClassUtil.getDeclaredField(checkObj.getClass(), checkFiled);
                field.setAccessible(true);
                String checkVal = field.get(checkObj).toString();
                if(fileContentCheckMap.get(file.getName()).contains(checkVal)) {
                    log.info("{} 已经写入文件，不需要重复写入!!!!!!!!跳过该数据。。",checkVal);
                }
                return;
            }
            BufferedWriter output = new BufferedWriter(new FileWriter(file, true));
            for (Object obj : objs) {
                String pushData  = getTextValByEntity(obj);
                output.write(pushData);
            }
            output.flush();
            output.close();
        } catch (Exception e) {
            log.error("写入文件错误!!!!!!!!",e);
        }
    }
    

    private  void generateAttitudeFile(String hexData) {
        List<AttitudeData> listData = new ArrayList<>();
        listData.add(generateAttitudeData(StrUtil.subWithLength(hexData, 70*2,43*2)));
        listData.add(generateAttitudeData(StrUtil.subWithLength(hexData, 113*2,43*2)));
        listData.add(generateAttitudeData(StrUtil.subWithLength(hexData, 156*2,43*2)));
        listData.add(generateAttitudeData(StrUtil.subWithLength(hexData, 199*2,43*2)));
        assistCacheData.getAttitudeDataList().addAll(listData);
        
//        AttitudeData firstData =  listData.get(0);
//        validateCreateFolder(firstData, classTimeMap.get(AttitudeData.class));
//        File curFile =  getFile(String.format(ASSIST_NAME_FORMAT, fileName,getFileIndex(firstData),"Attitude"), listData.get(0));
//        pushDataToFile(curFile,"satellite_second",listData.toArray());
    }

    private  AttitudeData generateAttitudeData(String hexData) {
//        log.info("generateAttitudeData :{}",hexData);
        AttitudeData data = new AttitudeData();
        data.setSatellite_second(Long.valueOf(StrUtil.subWithLength(hexData, 0*2,4*2), 16).toString());
        data.setSatellite_ms(Long.valueOf(StrUtil.subWithLength(hexData, 4*2,2*2), 16).toString());
        data.setAngularVelX(transToFloat(StrUtil.subWithLength(hexData, 6*2,4*2)));
        data.setAngularVelY(transToFloat(StrUtil.subWithLength(hexData, 10*2,4*2)));
        data.setAngularVelZ(transToFloat(StrUtil.subWithLength(hexData, 14*2,4*2)));
        data.setRoll(transToFloat(StrUtil.subWithLength(hexData, 18*2,4*2)));
        data.setPitch(transToFloat(StrUtil.subWithLength(hexData, 22*2,4*2)));
        data.setYaw(transToFloat(StrUtil.subWithLength(hexData, 26*2,4*2)));
        data.setRollVel(transToFloat(StrUtil.subWithLength(hexData, 30*2,4*2)));
        data.setPitchVel(transToFloat(StrUtil.subWithLength(hexData, 34*2,4*2)));
        data.setYawVel(transToFloat(StrUtil.subWithLength(hexData, 38*2,4*2)));
        data.setAttitude_mode(HexUtil.hex2Bin(StrUtil.subWithLength(hexData, 42*2,1*2)));
        return data;
    }
    
    private  String transToFloat(String hexVal) {
        try {
            Long l = Long.parseLong(hexVal, 16);
            /* 若值中有科学计数e */
            BigDecimal bigDecimal = new BigDecimal(Float.intBitsToFloat(l.intValue()));
            return bigDecimal.setScale(6, BigDecimal.ROUND_HALF_DOWN).toString();
        } catch (Exception e) {
            log.info(hexVal,e);
        }
        throw new RuntimeException("error");
    }

    private  void generateSensorFile(String hexData) {
        List<SensorAData> listAData = new ArrayList<>();
        List<SensorBData> listBData = new ArrayList<>();
        generateSensorData(listAData,listBData,StrUtil.subWithLength(hexData, 242*2,47*2));
        generateSensorData(listAData,listBData,StrUtil.subWithLength(hexData, 289*2,47*2));
        generateSensorData(listAData,listBData,StrUtil.subWithLength(hexData, 336*2,47*2));
        generateSensorData(listAData,listBData,StrUtil.subWithLength(hexData, 383*2,47*2));
        assistCacheData.getSensorADataList().addAll(listAData);
//        assistCacheData.getSensorBDataList().addAll(listBData);
        
//        SensorAData firstA = listAData.get(0);
//        validateCreateFolder(firstA, classTimeMap.get(SensorAData.class));
//        File curFileA =  getFile(String.format(ASSIST_NAME_FORMAT, fileName,getFileIndex(firstA),"SensorA"),listAData.get(0));
//        pushDataToFile(curFileA,"sensorA_second", listAData.toArray());
//        
//        SensorBData firstB = listBData.get(0);
//        validateCreateFolder(firstB, classTimeMap.get(SensorBData.class));
//        File curFileB =  getFile(String.format(ASSIST_NAME_FORMAT, fileName,getFileIndex(firstB),"SensorB"), listBData.get(0));
//        pushDataToFile(curFileB,"sensorB_second", listBData.toArray());
    }


    private  void generateSensorData(List<SensorAData> listA, List<SensorBData> listB, String hexData) {
//        log.info("generateSensorData :{}",hexData);
        SensorAData dataA = new SensorAData();
        dataA.setSensorA_second(Long.valueOf(StrUtil.subWithLength(hexData, 0*2,4*2), 16).toString());
        double sensorA_ms = NumberUtil.mul(Long.valueOf(StrUtil.subWithLength(hexData, 4*2,1*2), 16)*65535+Long.valueOf(StrUtil.subWithLength(hexData, 5*2,2*2), 16),0.04096);
        dataA.setSensorA_ms(String.valueOf(sensorA_ms));
        dataA.setSensorA_q4(String.valueOf(NumberUtil.div(Long.valueOf(StrUtil.subWithLength(hexData, 7*2,4*2), 16).doubleValue(), 2147483647)));
        dataA.setSensorA_q1(String.valueOf(NumberUtil.div(Long.valueOf(StrUtil.subWithLength(hexData, 11*2,4*2), 16).doubleValue(), 2147483647)));
        dataA.setSensorA_q2(String.valueOf(NumberUtil.div(Long.valueOf(StrUtil.subWithLength(hexData, 15*2,4*2), 16).doubleValue(), 2147483647)));
        dataA.setSensorA_q3(String.valueOf(NumberUtil.div(Long.valueOf(StrUtil.subWithLength(hexData, 19*2,4*2), 16).doubleValue(), 2147483647)));
        
        SensorBData dataB = new SensorBData();
        dataB.setSensorB_second(Long.valueOf(StrUtil.subWithLength(hexData, 23*2,4*2), 16).toString());
        double sensorB_ms = NumberUtil.mul(Long.valueOf(StrUtil.subWithLength(hexData, 27*2,1*2), 16)*65535+Long.valueOf(StrUtil.subWithLength(hexData, 28*2,2*2), 16),0.04096);
        dataB.setSensorB_ms(String.valueOf(sensorB_ms));
        dataB.setSensorB_q4(String.valueOf(NumberUtil.div(Long.valueOf(StrUtil.subWithLength(hexData, 30*2,4*2), 16).doubleValue(), 2147483647)));
        dataB.setSensorB_q1(String.valueOf(NumberUtil.div(Long.valueOf(StrUtil.subWithLength(hexData, 34*2,4*2), 16).doubleValue(), 2147483647)));
        dataB.setSensorB_q2(String.valueOf(NumberUtil.div(Long.valueOf(StrUtil.subWithLength(hexData, 38*2,4*2), 16).doubleValue(), 2147483647)));
        dataB.setSensorB_q3(String.valueOf(NumberUtil.div(Long.valueOf(StrUtil.subWithLength(hexData, 42*2,4*2), 16).doubleValue(), 2147483647)));
        String effectiveness = Integer.toBinaryString(HexUtil.hexToBytes(StrUtil.subWithLength(hexData, 46*2,1*2))[0] & 0x03);
        
        dataA.setSensorA_effect(effectiveness.substring(0,1));
        dataB.setSensorB_effect(effectiveness.substring(1));
        listB.add(dataB);
        listA.add(dataA);
    }

    private  String getFileIndex(BaseData data) {
        Integer fileIndex = classTimeMap.get(data.getClass()).getFileIndex();
        return String.format("%02d", fileIndex);
    }
    
    private  CameraData generateCameraFile(String cameraData) {
        CameraData data = generateCameraAssistData(cameraData);
        data.calcImageTime();
//        log.info("getPackageID ==>> {}",data.getPackageID());
        if(!isStartHandler) {
            /* 首次启动拿到的包ID可能不为1，直接丢掉*/
            if(!Integer.valueOf(data.getPackageID()).equals(1)) {
                return null;
            }
            assistCacheData = new AssistCacheData();
            isStartHandler  = true;
            /*丢弃废数据*/
            reseBand();
        }
        assistCacheData.getCameraDataList().add(data);
        //开始创建文件夹
//        validateCreateFolder(data, classTimeMap.get(CameraData.class));
//        File curFile =  getFile(String.format(ASSIST_NAME_FORMAT,fileName,getFileIndex(data),"Camera"), data);
//        pushDataToFile(curFile,StringUtils.EMPTY, data);
        return data;
    }
    
//    private  void validateCreateFolder(BaseData data,FileInfo info) {
//        if(null == info){
//            info = new FileInfo();
//            classTimeMap.put(data.getClass(), info);
//        }
//        String folderName = data.getNewFolder(SPLIT_INTERVAL, info.getLastTime());
//        //需要创建文件夹目录
//        if(StringUtils.isNotEmpty(folderName)) {
//            info.setFolder(folderName);
//            File folder = new File(OUT_FILE_PATH.concat(folderName));
//            if(!folder.exists()) {
//                folder.mkdirs();
//            }
//            info.setFileIndex(info.getFileIndex()+1);
//            info.setLastTime(data.getLastTime());
//        }
//    }
    
    /**
     * 参见 表3-4 相机辅助数据
     * @param cameraData 辅助数据 
     * @return
     */
    private  CameraData generateCameraAssistData(String cameraData) {
       CameraData data =  new CameraData();
       data.setPackageID(Integer.valueOf(StrUtil.subWithLength(cameraData, 3*2,1*2), 16).toString());
       data.setCameraID(StrUtil.subWithLength(cameraData, 4*2,1*2).toUpperCase());
       data.setWork_mode(StrUtil.subWithLength(cameraData, 5*2,1*2).concat("H"));
       data.setCount_20m(Integer.valueOf(StrUtil.subWithLength(cameraData, 6*2,3*2), 16).toString());
       data.setCount_40m(Integer.valueOf(StrUtil.subWithLength(cameraData, 9*2,3*2), 16).toString());
       data.setB01_exposure_level(Long.valueOf(StrUtil.subWithLength(cameraData, 12*2,1*2), 16).toString());
       data.setB02_exposure_level(Long.valueOf(StrUtil.subWithLength(cameraData, 13*2,1*2), 16).toString());
       data.setB03_exposure_level(Long.valueOf(StrUtil.subWithLength(cameraData, 14*2,1*2), 16).toString());
       data.setB04_exposure_level(Long.valueOf(StrUtil.subWithLength(cameraData, 15*2,1*2), 16).toString());
       data.setB05_exposure_level(Long.valueOf(StrUtil.subWithLength(cameraData, 16*2,1*2), 16).toString());
       data.setB06_exposure_level(Long.valueOf(StrUtil.subWithLength(cameraData, 17*2,1*2), 16).toString());
       data.setB07_exposure_level(Long.valueOf(StrUtil.subWithLength(cameraData, 18*2,1*2), 16).toString());
       data.setB08_exposure_level(Long.valueOf(StrUtil.subWithLength(cameraData, 19*2,1*2), 16).toString());
       data.setExposure_time(Integer.valueOf(StrUtil.subWithLength(cameraData, 20*2,2*2),16).toString());
       data.setAnalog_gain(Integer.valueOf(StrUtil.subWithLength(cameraData, 22*2,1*2),16).toString());
       data.setPulse_state(StrUtil.subWithLength(cameraData, 23*2,1*2)+"H");
       String gnssTime = Long.valueOf(StrUtil.subWithLength(cameraData, 24*2,4*2),16)+"."+Long.valueOf(StrUtil.subWithLength(cameraData, 28*2,2*2),16);
       data.setGNSS_timestamp(gnssTime);
       String onboardTime = Long.valueOf(StrUtil.subWithLength(cameraData, 30*2,4*2),16)+"."+Long.valueOf(StrUtil.subWithLength(cameraData, 34*2,2*2),16);
       data.setOnboard_timestamp(onboardTime);
       data.setPulse_count(Long.valueOf(StrUtil.subWithLength(cameraData, 36*2,4*2),16).toString());
       data.setLocal_count(Long.valueOf(StrUtil.subWithLength(cameraData, 40*2,4*2),16).toString());
       data.setOutput_mode(StrUtil.subWithLength(cameraData, 44*2,1*2)+"H");
       data.setImage_mode(StrUtil.subWithLength(cameraData, 45*2,1*2)+"H");
       data.setTransmission_mode(StrUtil.subWithLength(cameraData, 46*2,1*2)+"H");
       /*剩余三个字节为保留字段，不解析*/
       return data;
    }
    
    private  <T> String getTextHeaderByEntity(Object data) {
        StringBuffer sb = new StringBuffer();
        Field[] fields =  data.getClass().getDeclaredFields();
        for (Field field : fields) {
            if(null == field.getAnnotation(Transient.class)) {
                sb.append(field.getName()).append(StringUtils.SPACE);
            }
        }
        sb.append("\n");
        return sb.toString();
    }
    
    
    public  String transTextVal(String str,int length){
        StringBuffer sb = new StringBuffer();
        try {
            int remain = length - str.length();//计算所需补充空格长度
            if(remain == 0) {
                return str;
            }
            int midRemain = remain/2;
            /*前补*/
            for(int index = 0 ; index< remain-midRemain ;index++){
                sb.append(StringUtils.SPACE);
            }
            sb.append(str);
            /*后补*/
            if(midRemain > 0 ) {
                for(int index = sb.length() ; index< length ;index++){
                    sb.append(StringUtils.SPACE);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return sb.toString();
    }
    private  String getTextValByEntity(Object data) {
        StringBuffer sb = new StringBuffer();
        Field[] fields =  data.getClass().getDeclaredFields();
        for (Field field : fields) {
            if(null == field.getAnnotation(Transient.class)) {
                Integer length = field.getName().length()+StringUtils.SPACE.length();
                field.setAccessible(true);
                try {
                    sb.append(transTextVal(field.get(data).toString(),length));
//                    sb.append(field.get(data).toString()).append(",");
                } catch (Exception e) {
                    log.error(e.getMessage(),e);
                }
            }
        }
        sb.append("\n");
        return sb.toString();
    }
    
    private  String transToNormalHex(String hexData,int bitLength,int moveIndex) {
        StringBuffer sb = new StringBuffer();
        for (int index = bitLength; index <= hexData.length(); index += bitLength) {
            String str = hexData.substring(index-bitLength, index);
            sb.append(str.substring(moveIndex));
        }
        return sb.toString();
    }
}

package com.ht.cloud.thread;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.RandomUtil;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.factory.VirtualThreadExecutorSingleton;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.DelayFlagEnum;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;
import com.ht.cloud.service.IBParamImageService;
import com.ht.cloud.service.ITDBPackageDataService;
import com.ht.cloud.telemetry.param.ProtocolParam;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
public class AlnesImageGenerateThread extends Thread {

    private BTelemetryPlan telemetryPlan;

    private BSatellite satellite;

    private BPackage imgPackage;

    private IBParamImageService paramImageService;

    private List<BParamImage> paramImageList;

    private BParamImage handleParamImage;

    public AlnesImageGenerateThread(BTelemetryPlan telemetryPlan, BSatellite satellite, BPackage imgPackage) {
        super("组网图像生成##" + satellite.getCnName());
        this.telemetryPlan = telemetryPlan;
        this.telemetryPlan.setActualStartTime(telemetryPlan.getActualStartTime().minusMinutes(5));
        this.telemetryPlan.setActualEndTime(telemetryPlan.getActualEndTime().plusMinutes(5));
        this.satellite = satellite;
        this.imgPackage = imgPackage;
        this.paramImageService = SpringUtil.getBean(IBParamImageService.class);
        this.paramImageList = new ArrayList<>();
        log.info("{}#，查询时间段【{}】~【{}】", getName(), LocalDateTimeUtil.formatNormal(telemetryPlan.getActualStartTime()), LocalDateTimeUtil.formatNormal(telemetryPlan.getActualEndTime()));
    }

    @Override
    public void run() {
        // 关联的包ID
        Long[] pkgIds = new Long[]{imgPackage.getId()};
        /* 先找出对应的包数据 */
        Set<BPackageData> packageDataList = SpringUtil.getBean(ITDBPackageDataService.class)
                .query(pkgIds, TimeTypeEnum.SATELLITE_TIME, new TelemetryTypeEnum[]{TelemetryTypeEnum.REALTIME},
                        Boolean.FALSE, telemetryPlan.getActualStartTime(), telemetryPlan.getActualEndTime());
        /**
         * IMG003 图像包ID
         * IMG004 图像总包数
         * IMG005  图像包计数
         * IMG006  图像包数据
         */
        String imageIdParamCode = "IMG003", imageCountParamCode = "IMG005", imageCountTotalParamCode = "IMG004", imageDataParamCode = "IMG006";

        if (CollectionUtil.isNotEmpty(packageDataList)) {
            // 先判断是否为残缺的包
            BPackageData fistPkgData = CollectionUtil.getFirst(packageDataList);
            // 包计数及ID提取
            BParamData fistImageCountData = getFixedData(imageCountParamCode, fistPkgData.getData());
            // 存在残缺数据，找到上一圈未结束的图像信息
            if (fistImageCountData.getParamValue() > 0) {
                BParamData fistImageIdData = getFixedData(imageIdParamCode, fistPkgData.getData());
                BPackageData lastImagePkgData = new BPackageData();
                // 剔除残缺的数据
                packageDataList.forEach(bPackageData -> {
                    BParamData imageCountData = getFixedData(imageIdParamCode, fistPkgData.getData());
                    // 寻找到计数0,并不全时间段
                    if (imageCountData.getParamValue().intValue() == 0) {
                        BParamImage paramImage = paramImageService.lambdaQuery().eq(BParamImage::getSatelliteId, satellite.getId()).eq(BParamImage::isComplete, Boolean.FALSE).one();
                        if (ObjectUtil.isNotNull(paramImage)
                                && paramImage.getImageId() == fistImageIdData.getParamValue().intValue()) {
                            BTelemetryPlan fixTelemetryPlan = new BTelemetryPlan(telemetryPlan.getId()
                                    , paramImage.getStartTime(), DateUtil.toLocalDateTime(lastImagePkgData.getSatelliteTime()));
                            // 数据拼接
                            VirtualThreadExecutorSingleton.getInstance().execute(new AlnesImageGenerateThread(fixTelemetryPlan, satellite, imgPackage));
                            paramImageService.removeById(paramImage);
                        }
                        return;
                    }
                    lastImagePkgData.setSatelliteTime(bPackageData.getSatelliteTime());
                    bPackageData.setValid(false);
                });
            }
            /*  剔除掉错误的数据 */
            packageDataList.removeIf(item -> !item.getValid());
            StringBuilder imageBuffer = new StringBuilder();
            setHandleParamImage(new BParamImage());
            // 开始循环包
            AtomicInteger checkIdx = new AtomicInteger();
            packageDataList.forEach(bPackageData -> {
                BParamData imageCountData = getFixedData(imageCountParamCode, bPackageData.getData());
                String imageData = getFixedData(imageDataParamCode, bPackageData.getData()).getRawValue();
                // 处理正常的图像数据,图像计数必须从0开始
                if (imageCountData.getParamValue().intValue() == 0) {
                    log.info("发现图像计数0，新起图片");
                    // 这种情况是新起了图片
                    BParamData imageIdData = getFixedData(imageIdParamCode, bPackageData.getData());
                    resetImageInfo(imageBuffer);
                    BParamImage paramImage = getHandleParamImage();
                    imageBuffer.setLength(0);
                    imageBuffer.append(imageData.substring(imageData.indexOf("7600320000FFD8") + 10));
                    // 提取图片统计
                    BParamData imageCountTotalData = getFixedData(imageCountTotalParamCode, bPackageData.getData());
                    long imageSec = HexUtil.hexToLong(imageData.substring(0, 4 * 2));
                    LocalDateTime imageTime = satellite.getAlnesFrameParseConfig().getSatelliteTimeBaseTime().plusSeconds(imageSec);
                    paramImage.setImageInfo(imageIdData.getParamValue().intValue()
                            , imageCountTotalData.getParamValue().intValue() - 1
                            , satellite.getId(), DateUtil.toLocalDateTime(bPackageData.getSatelliteTime())
                            , imageTime, telemetryPlan.getId());
                    checkIdx.set(0);
                } else {
                    BParamImage paramImage = getHandleParamImage();
                    paramImage.setUnEmpty(true);
                    // 由于图片不大，所以直接存到内存里面去
                    int imgIdx = imageCountData.getParamValue().intValue();
                    if (imgIdx - checkIdx.get() != 1) {
                        log.info("总计数[{}],跳变计数:{}=>>{}【{}】,差值:{}", paramImage.getImagePkgTotal(), checkIdx.get(), imageCountData.getRawValue(), imgIdx, imgIdx - checkIdx.get());
                    }
                    checkIdx.set(imgIdx);
                    if (ObjectUtil.isNotNull(paramImage.getImagePkgTotal())
                            && imageCountData.getParamValue().intValue() == paramImage.getImagePkgTotal()) {
                        paramImage.setEndTime(DateUtil.toLocalDateTime(bPackageData.getSatelliteTime()));
                        // 最后一行图像数据
                        imageBuffer.append(imageData.substring(0, imageData.indexOf("FFD976003200") + 4));
                        imageGenerateAndUploadToObs(imageBuffer, paramImage);
                    } else {
                        imageBuffer.append(imageData);
                    }
                }
            });
            // 残缺图像信息缓存
            BParamImage paramImage = getHandleParamImage();
            if (paramImage.isUnEmpty()) {
                paramImageList.add(paramImage);
            }
            if (CollectionUtil.isNotEmpty(paramImageList)) {
                paramImageService.saveBatch(paramImageList);
            }
        }

    }

    public BParamData getFixedData(String paramCode, byte[] data) {
        BParam param = CacheManager.getBParam(satellite.getId(), paramCode);
        ProtocolParam protocolParam = CacheManager.getParamIdProtocolParamCache(param.getId());
        try {
            return protocolParam.unpack(null, DelayFlagEnum.REALTIME, data, null, null, Boolean.FALSE);
        } catch (Exception e) {
            log.error("卫星[{}]参数[{}]提取异常！", param.getSatelliteId(), param.getParaCode());
            e.printStackTrace();
            return null;
        }
    }

    public void imageGenerateAndUploadToObs(StringBuilder imageBuffer, BParamImage paramImage) {
        try {
            String imageName = String.format("%s_%s.jpg", LocalDateTimeUtil.format(paramImage.getImageTime(), DatePattern.PURE_DATETIME_PATTERN), RandomUtil.randomString(5));
            File imageFile = new File(CacheManager.getTempPath() + imageName);
            FileOutputStream fileOutputStream = new FileOutputStream(imageFile);
            BufferedOutputStream bufferedOutputStream = new BufferedOutputStream(fileOutputStream);
            // 读取源文件的字节并写入目标文件
            byte[] buffer = HexUtil.hexToBytes(imageBuffer.toString());
            bufferedOutputStream.write(buffer, 0, buffer.length);
            bufferedOutputStream.close();
            log.info("生成图像 {}", imageName);
            String pushUrl = HWOBSUtil.multipartUploadByFileName("common-assets", "sat-manager/sat-image/" + satellite.getEnName(), imageFile).getObjectUrl();
            paramImage.setComplete(true);
            paramImageList.add(paramImage);
            paramImage.setImageUrl(pushUrl);
            resetImageInfo(imageBuffer);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void resetImageInfo(StringBuilder imageBuffer) {
        imageBuffer.setLength(0);
        setHandleParamImage(new BParamImage());
    }

    public BParamImage getHandleParamImage() {
        return handleParamImage;
    }

    public void setHandleParamImage(BParamImage handleParamImage) {
        this.handleParamImage = handleParamImage;
    }
}

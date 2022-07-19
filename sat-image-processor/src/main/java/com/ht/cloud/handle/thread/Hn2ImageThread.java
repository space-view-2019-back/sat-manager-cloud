package com.ht.cloud.handle.thread;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.bo.BandCacheInfo;
import com.ht.cloud.bo.BandDataInfo;
import com.ht.cloud.bo.BandTiffInfo;
import com.ht.cloud.bo.ImageConfig;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.util.FileUtils;
import com.ht.cloud.util.ServiceUtil;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.gdal.gdal.Band;
import org.gdal.gdal.Dataset;
import org.gdal.gdal.Driver;
import org.gdal.gdal.gdal;
import org.gdal.gdalconst.gdalconst;

@Slf4j
@NoArgsConstructor
public class Hn2ImageThread extends Thread {

    private BandDataInfo bandDataInfo;

    private ImageConfig imageConfig;

    private BSatellite satellite;

    private int TRANS_DATA_LENGTH = 3960;

    private BandCacheInfo cacheBandInfo;

    public Hn2ImageThread(BandDataInfo bandDataInfo, ImageConfig imageConfig, BSatellite satellite, BandCacheInfo cacheBandInfo) {
        super();
        this.bandDataInfo = bandDataInfo;
        this.imageConfig = imageConfig;
        this.satellite = satellite;
        this.cacheBandInfo = cacheBandInfo;
    }


    @Override
    public void run() {
        TimeInterval timer = DateUtil.timer();
        gdal.AllRegister();
        gdal.SetConfigOption("GDAL_FILENAME_IS_UTF8", "YES");
        Driver oDriver = gdal.GetDriverByName("GTiff");
        if (oDriver == null) {
            log.error(" GTiff驱动不可用！");
            return;
        }
        Dataset dataset = getDataset(oDriver, bandDataInfo);
        Band band = dataset.GetRasterBand(1);// 波段 (色彩)
        int totalSize = bandDataInfo.getSDataList().size();
        for (int index = 0; index < totalSize; index++) {
            // 参数说明： 起始x 起始y x数量(行) y数量(列) 数据类型 数组
            band.WriteRaster(0, bandDataInfo.getRow(), bandDataInfo.getTiffInfo().getWidth(), 1, bandDataInfo.getSDataList().get(index));
            bandDataInfo.addRow();
        }
        bandDataInfo.getSDataList().clear();
        band.delete();
        dataset.delete();
        oDriver.delete();
        log.info("TIFF图片生成完成=>>{},耗时{}S", bandDataInfo.getTiffInfo().getTiffPath(), timer.intervalSecond());
        cacheBandInfo.setComplete(true);
        ServiceUtil.getRedisService().hSet(cacheBandInfo.getRedisKey(), cacheBandInfo.getImageKey(), JacksonUtil.toJsonString(cacheBandInfo));
    }



    private String getCurFolder() {
        return cacheBandInfo.getOrbitGroup();
    }

    private Dataset getDataset(Driver oDriver, BandDataInfo bandDataInfo) {
        Dataset dataset = null;
        if (!bandDataInfo.isAdd()) {
            BandTiffInfo tiffInfo = bandDataInfo.getTiffInfo();
            tiffInfo.setSubFolder(cacheBandInfo.getImageKey());
            tiffInfo.setOutPath(imageConfig.getOutPath());
            tiffInfo.setFolder(getCurFolder());
            String tiffName = String.format(imageConfig.getTiffNameFormat(), satellite.getEnName(), cacheBandInfo.getComChipKey());
            bandDataInfo.getTiffInfo().setTiffName(tiffName);
            FileUtils.mkdir(bandDataInfo.getTiffInfo().getPath());
            FileUtils.clean(bandDataInfo.getTiffInfo().getTiffPath());
            bandDataInfo.setAdd(true);
            log.info("开始生成图片  ==>>  {}", bandDataInfo.getTiffInfo().getTiffPath());
            dataset = oDriver.Create(bandDataInfo.getTiffInfo().getTiffPath(), bandDataInfo.getTiffInfo().getWidth(),
                    bandDataInfo.getSDataList().size(), 1, gdalconst.GDT_Int16);
            bandDataInfo.setDataset(dataset);
        } else {
            dataset = bandDataInfo.getDataset();
        }
        return dataset;
    }

}

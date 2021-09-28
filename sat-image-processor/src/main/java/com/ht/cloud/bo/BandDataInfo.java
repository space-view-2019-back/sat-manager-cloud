 package com.ht.cloud.bo;

import org.gdal.gdal.Dataset;
import org.opencv.core.Mat;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class BandDataInfo {

    private StringBuffer content = new StringBuffer();

    private Integer row = -1;
    
    private Integer band = 0;
    
    private Integer imageCount = 1;

    private Integer startCacheRow = 0;
    
    private Dataset dataset;
    
    private Mat mat;
    
    private BandDataInfo copyBandData;
    
    private Boolean waitClearCache = false;

    private BandTiffInfo tiffInfo;
    
    private BandDataInfo oldBandData;
    
    private Integer lastRows = 0;
    
    private Integer lastCols = 0;
    
    public Integer getBandRow() {
        return content.length() / (tiffInfo.getWidth() * 4);
    }

    public String getBandContent() {
        int calcWidth = tiffInfo.getWidth() *4;
        String bandContent = content.substring(0, calcWidth);
        content.delete(0, calcWidth);
        row++;
//        if(null != copyBandData) {
//            copyBandData.setRow(copyBandData.getRow()+1);
//        }
        return bandContent;
    }

    public void setTiffInfo(BandTiffInfo tiffInfo) {
        this.tiffInfo = tiffInfo;
        this.startCacheRow = tiffInfo.getHeight() - tiffInfo.getRepeatHeight();
    }

    public void clearDataset() {
        dataset.delete();
        dataset = null;
    }
    
    public void clearMat() {
        mat = null;
    }

    public BandDataInfo(Integer band) {
        super();
        this.band = band;
    }

    public void newTiff() {
        copyBandData = new BandDataInfo(this.band);
        copyBandData.setRow(0);
        copyBandData.setImageCount(this.imageCount+1);
        copyBandData.setTiffInfo(new BandTiffInfo(tiffInfo.getWidth(), tiffInfo.getHeight(), tiffInfo.getRepeatHeight()));
        copyBandData.getTiffInfo().setWidth(tiffInfo.getWidth());
        lastRows = 0;
        lastCols = 0;
    }

    public Integer getLastRows() {
        return lastRows == getTiffInfo().getWidth() -1 ? 0 : lastRows;
    }
    
}

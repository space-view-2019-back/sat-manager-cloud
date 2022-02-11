 package com.ht.cloud.handle;

import com.ht.cloud.entity.BSatellite;

public class ImageProcessorFactory {
     
    public static ImageProcessor  getImageProcessorUtil(BSatellite satellite,String filePath,String outPath) {
        switch (satellite.getEnName()) {
            case "XMU1":
                return new XmuImageProcessorFIle(satellite,filePath,outPath);
            case "MD1":
                return new MD1ImageProcessor(satellite,filePath,outPath);  
            default:
                break;
        }
        return null;
    }
}

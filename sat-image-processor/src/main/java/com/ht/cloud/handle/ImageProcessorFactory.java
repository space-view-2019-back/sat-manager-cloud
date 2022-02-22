 package com.ht.cloud.handle;

import com.ht.cloud.bo.DataTransFileInfo;
import com.ht.cloud.entity.BSatellite;

public class ImageProcessorFactory {
     
    public static ImageProcessor  getImageProcessorUtil(BSatellite satellite,DataTransFileInfo fileInfo) {
        switch (satellite.getEnName()) {
            case "XMU1":
                return new XmuImageProcessorFIle(satellite,fileInfo);
            case "MD1":
                return new MD1ImageProcessor(satellite,fileInfo);  
            default:
                break;
        }
        return null;
    }
}

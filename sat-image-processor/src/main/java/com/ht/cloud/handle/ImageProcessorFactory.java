 package com.ht.cloud.handle;

import com.ht.cloud.entity.BSatellite;

public class ImageProcessorFactory {
     
    public static ImageProcessor  getImageProcessorUtil(BSatellite sat) {
        switch (sat.getEnName()) {
            case "XMU1":
//                return new XmuImageProcessor(sat);  
                return null;  
            case "MD1":
                return new MD1ImageProcessor(sat);  
            default:
                break;
        }
        return null;
    }
}

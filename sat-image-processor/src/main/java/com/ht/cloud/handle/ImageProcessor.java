 package com.ht.cloud.handle;

import com.ht.cloud.entity.BSatellite;

import lombok.AllArgsConstructor;

@AllArgsConstructor
public abstract class ImageProcessor {
     
     public BSatellite satellite;

     public abstract void startParse(String filePath,String outPath);
     
}

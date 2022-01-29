 package com.ht.cloud.controller;

import java.net.URL;

import org.gdal.gdal.gdal;
import org.opencv.core.Core;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.handle.ImageProcessor;
import com.ht.cloud.handle.ImageProcessorFactory;
import com.ht.cloud.util.ServiceUtil;

import lombok.extern.slf4j.Slf4j;

@RequestMapping("/test")
@RestController
public class TestController {
    
    @RequestMapping(value = "/gdal")
    public  CommonResponse<Object> gdal() {
        gdal.AllRegister();
        gdal.SetConfigOption("GDAL_FILENAME_IS_UTF8","YES");
        org.gdal.gdal.Driver  oDriver = gdal.GetDriverByName( "GTiff");
        if (oDriver == null) {
            return CommonResponse.error(" GTiff驱动不可用!!!");
        }
        return CommonResponse.success();
    }
    
    @RequestMapping(value = "/opencv")
    public CommonResponse<Object> test() {
        ServiceUtil.loadOpencv();
        try {
            return CommonResponse.success(Core.getVersionString());
        } catch (Exception e) {
            return CommonResponse.error(" Opencv驱动不可用!!!");
        }
    }
    
    
    public static void main(String[] args) {
        ServiceUtil.loadOpencv();
//        BSatellite sat = new BSatellite();
//        sat.setEnName("XMU1");
//        sat.setId(11L);
//        ImageProcessor pro = ImageProcessorFactory.getImageProcessorUtil(sat);
//        String path = "G:\\share\\xmu_dec\\XMU_2021_10_05_22_27_33_ZW";
//        pro.startParse(path+"\\+Y_XMU_2021_10_05_22_27_33_ZW_01.dec", path+"//+Y_XMU_2021_10_05_22_27_33_ZW_01");
        
    }
}

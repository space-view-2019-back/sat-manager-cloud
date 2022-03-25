package com.ht.cloud.service.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.ht.cloud.bo.DataTransFileInfo;

/**
 * 
 * @author WangHuan
 * @date 2021年4月30日
 */
@FeignClient("sat-image-processor")
public interface SatImageProcessorService {

    @PostMapping("/imageData/handle")
    public void  handleImageData (@RequestBody DataTransFileInfo pushInfo);
    
}

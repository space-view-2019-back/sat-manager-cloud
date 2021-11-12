package com.ht.cloud.service.feign;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.hy.ReqFilePush;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 信息交互微服务接口远程调用
 * @author: JiachengLai
 * @create: 2021-04-19
 **/
@FeignClient("sat-information")
public interface InformationFeignService {

    /**
     * 文件推送到达通知接口  -- 推送至供应商
     */
    @PostMapping("/provider/info/filePush/notify")
    CommonResponse<Object> filePushNotify(@RequestBody List<ReqFilePush> push);

    @PostMapping(value = "/dataTransmission/end/notify")
    CommonResponse<Object> notifyDataTransmissionTaskEnd(@RequestParam("dataTransmissionId") Long dataTransmissionId);
}

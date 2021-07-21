package com.ht.cloud.service.feign;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.hy.ReqFilePush;

/**
 * 
 * Description:
 *
 * @author wh
 * @date 2021年07月20日
 */
@FeignClient("sat-information")
public interface InformationFeignService {

    /**
     * 文件推送到达通知接口  -- 推送至供应商
     *
     * @param data 消息体
     * @return
     */
    @PostMapping("/customized-23/info/filePush/notify")
    CommonResponse<Object> filePushNotify(@RequestBody List<ReqFilePush> push);

}

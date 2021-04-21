package com.ht.info.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.info.service.IDEnumerateService;
import com.ht.info.utils.TleUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tle")
public class TleController {

    @Autowired
    IDEnumerateService iDEnumerateService;

    /**
     * 爬取SpaceTrack或Celestrak上最新的TLE轨道信息
     *
     * @return
     */
    @RequestMapping(value = "/crawl-data", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Object> autoCrawlTleData() {
        TleUtil.getLatestTleData();
        return CommonResponse.success();
    }
}

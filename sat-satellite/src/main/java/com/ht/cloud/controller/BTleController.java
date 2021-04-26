package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.service.IBTleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 卫星轨道相关Controller
 */
@Slf4j
@RestController
@RequestMapping("bTle")
@RefreshScope
public class BTleController {

    @Autowired
    IBTleService ibTleService;

    /**
     * 查询最新的两行数
     * @param bTle
     * @return
     */
    @RequestMapping(value = "/getLatestTleBySatelliteId", method = {RequestMethod.GET, RequestMethod.POST})
    public CommonResponse<BTle> getLatestTleBySatelliteId(@RequestBody BTle bTle) {
        Long satelliteId = bTle.getSatelliteId();
        BTle tle = ibTleService.getLatestTleBySatelliteId(satelliteId);
        return CommonResponse.success(tle);
    }

    /**
     * /新增一条两行数,适用于操作人员手动新增数据
     * @param bTle
     * @return
     */
    @RequestMapping(value = "/insertOrUpdate", method = {RequestMethod.POST})
    public CommonResponse<String> insert(@RequestBody BTle bTle) {
        Long id = bTle.getId();
        if (null == id){
            ibTleService.save(bTle);
            return CommonResponse.success("新增成功");
        }else {
            ibTleService.updateById(bTle);
            return CommonResponse.success("更新卫星:" + bTle.getName() + " 的轨道信息成功");
        }
    }

    /**
     * 删除一条两行数
     * @param bTle
     * @return
     */
    @RequestMapping(value = "/delete", method = {RequestMethod.DELETE})
    public CommonResponse<String> delete(@RequestBody BTle bTle) {
        Long bTleId = bTle.getId();
        ibTleService.removeById(bTleId);
        return CommonResponse.success("删除id为" + bTleId + "的数据成功");
    }

    /**
     * 查询所有的两行数
     * @return
     */
    @RequestMapping(value = "/queryInfo",method = {RequestMethod.GET})
    public CommonResponse<List<BTle>> queryAll(){
        List<BTle> bTleList = ibTleService.lambdaQuery().orderByAsc(BTle::getId).list();
        return CommonResponse.success(bTleList);
    }
}

package com.ht.cloud.controller;


import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.response.Response;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.ResponseUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 卫星相关Controller
 */
@Slf4j
@RestController
@RequestMapping("satellite")
@RefreshScope
public class SatelliteController {
    @Autowired
    private IBTleService ibTleService;
    @Autowired
    private IBSatelliteService ibSatelliteService;
    @Autowired
    private IBParamService paramService;
    @Autowired
    private IBPackageService packageService;
    @Autowired
    IRedisService redisService;

    //卫星基本属性接口
    //删除卫星信息
    @RequestMapping(value = "/deleteInfo", method = {RequestMethod.DELETE})
    public Response delete(@RequestBody BSatellite satellite) {
        Long id = satellite.getId();
        ibSatelliteService.removeById(id);
        return ResponseUtil.successResponse("删除" + satellite.getCnName() + "成功");
    }

    /**
     * 查询卫星信息
     *
     * @return
     */
    @RequestMapping(value = "/queryInfo", method = {RequestMethod.POST})
    public Response querySetelliteInfo() {
        List<BSatellite> satellites = ibSatelliteService.lambdaQuery().orderByAsc(BSatellite::getId).list();
        return ResponseUtil.successResponse(satellites);
    }


    /**
     * 获取卫星对应的包信息和参数信息
     *
     * @param satelliteId
     * @return
     */
    @RequestMapping(value = "/queryParamBysatelliteId", method = {RequestMethod.POST})
    public Object queryParamBysatelliteId(@RequestParam("satelliteId") Long satelliteId) {

        //根据卫星ID对param进行分组
        Map<List<BSatellite>, List<BParam>> paramMap = new LinkedHashMap<>();
        Map<Long, List<BParam>> satelliteIdBParamsMap = paramService.lambdaQuery()
                .select(BParam::getId, BParam::getParaCode, BParam::getParaName, BParam::getMinValue, BParam::getMaxValue, BParam::getSatelliteId)
                .list().stream().collect(Collectors.groupingBy(BParam::getSatelliteId));

        //使用查询条件
        Map<Long,List<BParam>> listMap = new LinkedHashMap<>();
        listMap.put(satelliteId,satelliteIdBParamsMap.get(satelliteId));

        Map<Long, Map<String, List<BParam>>> map = new HashMap<>();
        listMap.forEach((satId, bParamList) -> {
            map.put(satId, bParamList.stream().collect(Collectors.groupingBy(e -> {
                return e.getParaCode().substring(0, 2);
            })));
        });

        Map<Long, Map<String, List<BParam>>> result = new HashMap<>();
        map.forEach((satId, pkgCodeBParamsMap) -> {
            Map<String, List<BParam>> temp = new HashMap<>();
            pkgCodeBParamsMap.forEach((pkgCode, bParams) -> {
                try {
                    BPackage pkg = packageService.lambdaQuery().eq(BPackage::getPkgCode, pkgCode).eq(BPackage::getSatelliteId, satId).list().get(0);
                    temp.put(pkg.getPkgCode() + pkg.getPkgDesc(), bParams);
                    result.put(satId, temp);
                } catch (Exception e) {
                }
            });
        });
        return ResponseUtil.successResponse(result);
    }

    // 启用/禁用卫星
    @ResponseBody
    @RequestMapping(value = "/toggleSatelliteStatus", method = {RequestMethod.POST})
    public Response toggleSatelliteStatus(@RequestBody BSatellite bSatellite) {
        Long id = bSatellite.getId();
        BSatellite satellite = ibSatelliteService.getById(id);
        Boolean status = satellite.getStatus();
        ibSatelliteService.lambdaUpdate().set(BSatellite::getStatus, !status)
                .eq(BSatellite::getId, id).update();
        return ResponseUtil.successResponse("ok");
    }

    //修改或新增卫星信息
    @ResponseBody
    @RequestMapping(value = "/saveOrUpdateSatellite", method = {RequestMethod.POST})
    public Response saveOrUpdateSatellite(@RequestBody BSatellite bSatellite) {
        // BSatellite satellite = JacksonUtil.parseObject(satelliteJson, BSatellite.class);
        /*若为新增卫星,则默认设置卫星可用*/
        Long satelliteId = bSatellite.getId();
        boolean isSave = false;
        if (satelliteId == null) {
            bSatellite.setStatus(true);
            isSave = true;
        }
        //保存卫星信息
        ibSatelliteService.saveOrUpdate(bSatellite);
        //保存卫星详细信息
        List<BSatellite> satelliteList = bSatellite.getBSatelliteDetails();
        // 如果是新建卫星，将卫星ID赋给卫星详情
        if (isSave) {
            satelliteList.forEach(item -> {
                item.setId(satelliteId);
            });
        }
        ibSatelliteService.lambdaUpdate().eq(BSatellite::getId, satelliteId).remove();
        ibSatelliteService.saveBatch(satelliteList);
        return ResponseUtil.successResponse();
    }
}

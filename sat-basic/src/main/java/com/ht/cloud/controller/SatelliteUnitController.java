package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.unit.QuerySatelliteUnitBo;
import com.ht.cloud.model.bo.unit.SaveSatelliteUnitBo;
import com.ht.cloud.model.bo.unit.ValidSatelliteUnitBo;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BSatelliteUnit;
import com.ht.cloud.model.entity.DEnumerate;
import com.ht.cloud.model.vo.QueryWatchVo;
import com.ht.cloud.model.vo.SelectVO;
import com.ht.cloud.model.vo.unit.SatelliteUnitConfigVo;
import com.ht.cloud.model.vo.unit.SatelliteUnitQueryVo;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.CollectionUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/satelliteUnit")
@Tag(name = "部件管理")
public class SatelliteUnitController {

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private IBSatelliteUnitService satelliteUnitService;

    @Autowired
    private IBWatchRuleService watchRuleService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private ISUserService userService;

    @Operation(summary = "获取部件列表")
    @SaCheckPermission(value = "satelliteUnit:display")
    @PostMapping(value = "/getQueryConfig")
    public CommonResponse<SatelliteUnitQueryVo> getQueryConfig() {
        List<SelectVO> unitGroupList = new ArrayList<>();
        SatelliteUnitQueryVo queryVo = new SatelliteUnitQueryVo(unitGroupList);
        satelliteUnitService.lambdaQuery().select(BSatelliteUnit::getUnitGroup, BSatelliteUnit::getUnitStyle, BSatelliteUnit::getProviderName).list().stream().collect(Collectors.groupingBy(BSatelliteUnit::getUnitGroup)).forEach((unitGroup, grupList) -> {
            queryVo.getUnitGroupList().add(unitGroup);
            SelectVO vo = new SelectVO(unitGroup);
            grupList.stream().map(item -> item.providerStyle()).collect(Collectors.toSet()).stream().forEach(providerStyle -> {
                vo.getChildren().add(SelectVO.lastVo(providerStyle));
            });
            unitGroupList.add(vo);
        });
        return CommonResponse.success(queryVo);
    }


    @Operation(summary = "获取部件统计查询列表")
    @SaCheckPermission(value = "satelliteUnitTotal:display")
    @PostMapping(value = "/getTotalQueryInfo")
    public CommonResponse<List<SelectVO>> getTotalQueryInfo(@RequestParam boolean groupByUnit) {
        List<BSatelliteUnit> satelliteUnitList = satelliteUnitService.lambdaQuery().list();
        Map<Long, String> satNameMap = satelliteService.lambdaQuery().select(BSatellite::getId, BSatellite::getCnName).list().stream().collect(Collectors.toMap(BSatellite::getId, BSatellite::getCnName));

        List<SelectVO> selectVOS = new ArrayList<>();
        if (groupByUnit) {
            satelliteUnitList.forEach(satelliteUnit -> {
                satelliteUnit.init();
                SelectVO unitGroupVO = pubSubVo(satelliteUnit.getUnitGroup(), null);
                SelectVO providerStyle = pubSubVo(satelliteUnit.providerStyle(), unitGroupVO);
                satelliteUnit.getUnitPersonList().forEach(item -> {
                    SelectVO satVo = pubSubVo(providerStyle.getValue() + StrUtil.COMMA + item.getSatId(), providerStyle);
                    satVo.setLabel(satNameMap.get(item.getSatId()));
                });
                selectVOS.add(unitGroupVO);
            });
        } else {
            Map<String, SelectVO> satNameVOMap = new HashMap<>();
            satelliteUnitList.forEach(satelliteUnit -> {
                satelliteUnit.init();
                //卫星聚合
                satelliteUnit.getUnitPersonList().forEach(item -> {
                    SelectVO satNameVO = pubSubVo(satNameVOMap, satNameMap.get(item.getSatId()));
                    SelectVO unitGroupVO = pubSubVo(satelliteUnit.getUnitGroup(), satNameVO);
                    SelectVO styleVo = pubSubVo(satelliteUnit.providerStyle() + StrUtil.COMMA + item.getSatId(), unitGroupVO);
                    styleVo.setLabel(satelliteUnit.providerStyle());
                });
            });
            selectVOS.addAll(satNameVOMap.values().stream().collect(Collectors.toList()));
        }
        return CommonResponse.success(selectVOS);
    }

    private SelectVO pubSubVo(String key, SelectVO mainSelectVo) {
        SelectVO selectVo = SelectVO.lastVo(key);
        if (ObjectUtil.isNotNull(mainSelectVo)) {
            if (CollectionUtil.isEmpty(mainSelectVo.getChildren())) {
                mainSelectVo.setChildren(new ArrayList<>());
            }
            if (!mainSelectVo.getChildren().contains(selectVo)) {
                mainSelectVo.getChildren().add(selectVo);
            }
        }
        return selectVo;
    }


    private SelectVO pubSubVo(Map<String, SelectVO> selectVOMap, String key) {
        SelectVO selectVo = selectVOMap.get(key);
        if (ObjectUtil.isNull(selectVo)) {
            selectVo = SelectVO.lastVo(key);
            selectVo.setChildren(new ArrayList<>());
            selectVOMap.put(key, selectVo);
        }
        return selectVo;
    }

    @Operation(summary = "获取供应商列表")
    @SaCheckPermission(value = "satelliteUnit:display")
    @PostMapping(value = "/getProviderConfig")
    public CommonResponse<List<String>> getProviderConfig() {
        SatelliteUnitConfigVo satelliteUnitConfigVo = getSatelliteConfig();
        return CommonResponse.success(satelliteUnitConfigVo.getProviderList());
    }


    private SatelliteUnitConfigVo getSatelliteConfig() {
        return JacksonUtil.parseObject(enumerateService.getValue("SATELLITE_UNIT_CONFIG"), SatelliteUnitConfigVo.class);
    }

    private void updateSatelliteConfig(SatelliteUnitConfigVo satelliteUnitConfigVo) {
        enumerateService.lambdaUpdate().set(DEnumerate::getValue, JacksonUtil.toJsonString(satelliteUnitConfigVo)).eq(DEnumerate::getLabel, "SATELLITE_UNIT_CONFIG").update();
    }


    @Operation(summary = "校验部件入库条件")
    @SaCheckPermission(value = "satelliteUnit:edit")
    @PostMapping(value = "/validUnitInfo")
    public CommonResponse validUnitInfo(@RequestBody ValidSatelliteUnitBo validSatelliteUnitBo) {
        boolean result = satelliteUnitService.lambdaQuery().ne(ObjectUtil.isNotNull(validSatelliteUnitBo.getId()),
                        BSatelliteUnit::getId, validSatelliteUnitBo.getId())
                .eq(StrUtil.isNotBlank(validSatelliteUnitBo.getUnitStyle()), BSatelliteUnit::getUnitStyle, validSatelliteUnitBo.getUnitStyle())
                .eq(StrUtil.isNotBlank(validSatelliteUnitBo.getProviderName()), BSatelliteUnit::getProviderName, validSatelliteUnitBo.getProviderName())
                .eq(StrUtil.isNotBlank(validSatelliteUnitBo.getDevice()), BSatelliteUnit::getDevice, validSatelliteUnitBo.getDevice())
                .count() > 0;
        if (result) {
            return CommonResponse.success();
        }
        return CommonResponse.error("存在相同的设备信息");
    }

    @Operation(summary = "保存部件信息")
    @SaCheckPermission(value = "satelliteUnit:edit")
    @PostMapping(value = "/saveSatelliteUnit")
    public CommonResponse saveSatelliteUnit(@Valid @RequestBody SaveSatelliteUnitBo saveSatelliteUnitBo) {
        if (CollectionUtil.isEmpty(saveSatelliteUnitBo.getUnitPersonList())) {
            return CommonResponse.error("部件负责人存必填");
        }
        BSatelliteUnit satelliteUnit = saveSatelliteUnitBo.transEty();
        Long loginId = StpUtil.getLoginIdAsLong();
        if (ObjectUtil.isNotNull(saveSatelliteUnitBo.getId())) {
            if (ObjectUtil.isNull(satelliteUnitService.getById(saveSatelliteUnitBo.getId()))) {
                return CommonResponse.error("ID不存在");
            }
            satelliteUnit.setUpdateUserId(loginId);
            satelliteUnit.setUpdateTime(LocalDateTime.now());
        } else {
            satelliteUnit.setCreateUserId(loginId);
            satelliteUnit.setCreateTime(LocalDateTime.now());
        }
        ValidSatelliteUnitBo validSatelliteUnitBo = saveSatelliteUnitBo.transValidEty();
        CommonResponse response = validUnitInfo(validSatelliteUnitBo);
        if (response.isStatus()) {
            return response;
        }
        satelliteUnitService.saveOrUpdate(satelliteUnit);
        boolean updateConfig = false;
        SatelliteUnitConfigVo satelliteUnitConfigVo = getSatelliteConfig();
        if (!satelliteUnitConfigVo.getUnitGroupList().contains(satelliteUnit.getUnitGroup())) {
            satelliteUnitConfigVo.getUnitGroupList().add(satelliteUnit.getUnitGroup());
            updateConfig = true;
        }
        if (!satelliteUnitConfigVo.getProviderList().contains(satelliteUnit.getProviderName())) {
            satelliteUnitConfigVo.getProviderList().add(satelliteUnit.getProviderName());
            updateConfig = true;
        }
        if (updateConfig) {
            updateSatelliteConfig(satelliteUnitConfigVo);
        }
        return CommonResponse.success();
    }

    @Operation(summary = "删除部件信息")

    @SaCheckPermission(value = "satelliteUnit:delete")
    @PostMapping(value = "/delete")
    public CommonResponse delete(@RequestParam Long dataId) {
        boolean result = satelliteUnitService.lambdaUpdate().eq(BSatelliteUnit::getId, dataId).eq(BSatelliteUnit::getCreateUserId, StpUtil.getLoginIdAsLong()).remove();
        if (result) {
            return CommonResponse.success();
        }
        return CommonResponse.error("无权限删除");
    }

    @Operation(summary = "查询部件列表")
    @SaCheckPermission(value = "satelliteUnit:display")
    @PostMapping(value = "/list")
    public CommonResponse<Page<BSatelliteUnit>> list(@RequestBody QuerySatelliteUnitBo satelliteUnitBo) {
        if (StrUtil.isNotBlank(satelliteUnitBo.getUnitGroup())) {
            String[] groupInfo = satelliteUnitBo.getUnitGroup().split("@");
            satelliteUnitBo.setUnitStyle(groupInfo[0]);
            satelliteUnitBo.setProviderName(groupInfo[1]);
            satelliteUnitBo.setUnitGroup(null);
        }
        if (StrUtil.isNotBlank(satelliteUnitBo.getSatelliteId())) {
            satelliteUnitBo.setSatelliteId(String.format(SystemGlobalConstant.SQL_LIKE_ONE, satelliteUnitBo.getSatelliteId()));
        }
        return CommonResponse.success(satelliteUnitService.listPage(satelliteUnitBo));
    }


    @Operation(summary = "查询部件授权信息")
    @SaCheckPermission(value = "satelliteUnit:display")
    @PostMapping(value = "/assignRuleList")
    public CommonResponse<Map<String, List<QueryWatchVo>>> assignRuleList(@RequestParam Long unitId) {
        Map<Long, String> satelliteMap = satelliteService.lambdaQuery().select(BSatellite::getId, BSatellite::getCnName).list().stream().collect(Collectors.toMap(BSatellite::getId, BSatellite::getCnName));
        Map<String, List<QueryWatchVo>> watchRuleMap = new HashMap<>();
        List<QueryWatchVo> watchRules = watchRuleService.assignRuleList(unitId);
        watchRules.stream().collect(Collectors.groupingBy(QueryWatchVo::getSatelliteId)).forEach((satId, ruleList) -> {
            watchRuleMap.put(satelliteMap.get(satId), ruleList);
        });
        return CommonResponse.success(watchRuleMap);
    }


    @Operation(summary = "获取卫星部件列表")
    @SaCheckPermission(value = "faultManagement:display")
    @PostMapping(value = "/getUnitQueryList")
    public CommonResponse<List<SelectVO>> getUnitQueryList(@RequestParam Long satelliteId) {
        List<SelectVO> unitGroupList = new ArrayList<>();
        satelliteUnitService.lambdaQuery().select(BSatelliteUnit::getId, BSatelliteUnit::getUnitGroup, BSatelliteUnit::getUnitStyle, BSatelliteUnit::getProviderName)
                .like(BSatelliteUnit::getUnitPersonInfo, String.format(SystemGlobalConstant.SQL_LIKE_ONE, satelliteId))
                .list().stream().collect(Collectors.groupingBy(BSatelliteUnit::getUnitGroup)).forEach((unitGroup, groupList) -> {
                    SelectVO vo = new SelectVO(unitGroup);
                    groupList.forEach(satelliteUnit -> {
                        SelectVO subVo = SelectVO.lastVo(satelliteUnit.providerStyle());
                        subVo.setValue(String.valueOf(satelliteUnit.getId()));
                        vo.getChildren().add(subVo);
                    });
                    unitGroupList.add(vo);
                });
        return CommonResponse.success(unitGroupList);
    }
}

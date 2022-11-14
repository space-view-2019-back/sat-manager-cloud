package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.UserPermissionModifyTypeEnum;
import com.ht.cloud.enums.UserPermissionTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.vo.ParamTotalVo;
import com.ht.cloud.vo.VxeTableVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/param")
public class ParamController {

    @Autowired
    private ISUserService userService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private IBPackageService packageService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private ISRoleTemplateService roleTemplateService;

    @Autowired
    private IRRoleParamService roleParamService;

    @Autowired
    private IRUserPermissionService userPermissionService;

    @Autowired
    private IBCustomizedPackageService customizedPackageService;

    @Autowired
    private IBCustomizedParamService customizedParamService;


    /**
     * 获取用户参数分配信息
     *
     * @param userId
     * @return
     */

    @PostMapping(value = "/getParamAssignInfo")
    public CommonResponse<?> getParamAssignInfo(@RequestParam(name = "userId", required = false) Long userId,
                                                @RequestParam(name = "roleIds", required = false) List<Long> roleIds,
                                                @RequestParam(name = "satelliteIds", required = true) List<Long> satelliteIds) {
        Set<String> userRoleParamSet = new HashSet<>();
        Map<Long, Integer> userCustomSatMap = new HashMap<>();
        Set<String> userAddParamSet = new HashSet<>();
        Set<String> userRemoveParamSet = new HashSet<>();
        Map<String, Object> retMap = new HashMap<>();
        boolean queryUser = false, queryRole = false;
        if (ObjectUtil.isNotEmpty(userId) && ObjectUtil.isNotEmpty(userService.getById(userId))) {
            queryUser = true;
            //用户角色参数
            userRoleParamSet = roleParamService.getAssignInfoByUserId(userId, satelliteIds).stream().filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).collect(Collectors.toSet());
            List<RUserPermission> userPerList = userPermissionService.getAssignInfoByUserId(Arrays.asList(userId), Arrays.asList(UserPermissionTypeEnum.PARAM, UserPermissionTypeEnum.CUSTOMIZED_PARAM), satelliteIds);
            //拿自定义的角色参数
            userPerList.stream().collect(Collectors.groupingBy(RUserPermission::getModifyType))
                    .forEach((modifyType, perList) -> {
                        if (UserPermissionModifyTypeEnum.ADD.equals(modifyType)) {
                            perList.forEach(perInfo -> {
                                userAddParamSet.add(String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, perInfo.getSatelliteId(), perInfo.getTypeDesc(), UserPermissionTypeEnum.CUSTOMIZED_PARAM.equals(perInfo.getType())));
                            });
                        }
                        if (UserPermissionModifyTypeEnum.REMOVE.equals(modifyType)) {
                            perList.forEach(perInfo -> {
                                userRemoveParamSet.add(String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, perInfo.getSatelliteId(), perInfo.getTypeDesc(), UserPermissionTypeEnum.CUSTOMIZED_PARAM.equals(perInfo.getType())));
                            });
                        }
                    });
            userCustomSatMap.putAll(userPermissionService
                    .lambdaQuery()
                    .eq(RUserPermission::getUserId, userId)
                    .eq(RUserPermission::getType, UserPermissionTypeEnum.SATELLITE)
                    .list()
                    .stream()
                    .collect(Collectors.toMap(RUserPermission::getSatelliteId, e -> e.getModifyType().getType())));
        }
        if (CollectionUtil.isNotEmpty(roleIds)) {
            queryRole = true;
        }
        List<VxeTableVO> selectList = new ArrayList<>();
        final List<BParam> allParamList = paramService.lambdaQuery()
                .select(BParam::getId, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId)
                .in(ArrayUtil.isNotEmpty(satelliteIds), BParam::getSatelliteId, satelliteIds)
                .orderByAsc(BParam::getParaCode).list();
        List<BSatellite> satList = satelliteService.lambdaQuery().in(ArrayUtil.isNotEmpty(satelliteIds), BSatellite::getId, satelliteIds).eq(BSatellite::getStatus, true).orderByAsc(BSatellite::getId).list();
        Map<Long, BSatellite> idBSatelliteMap = satList.stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
        List<Long> satIdList = satList.stream().map(BSatellite::getId).collect(Collectors.toList());

        final List<BPackage> allPackages = packageService.lambdaQuery().in(BPackage::getSatelliteId, satIdList).list();
        customizedPackageService.lambdaQuery().isNull(BCustomizedPackage::getUserId).in(BCustomizedPackage::getSatelliteId, satIdList).list().forEach(item -> {
            allPackages.add(BPackage.convertBCustomizedPackage(item));
        });
        Map<Long, List<BPackage>> satIdPkgsMap = allPackages.stream().collect(Collectors.groupingBy(BPackage::getSatelliteId));
        List<BCustomizedParam> customizedParamList = customizedParamService.lambdaQuery().isNull(BCustomizedParam::getUserId).in(BCustomizedParam::getSatelliteId, satIdList).list();

        for (BCustomizedParam item : customizedParamList) {
            allParamList.add(BParam.convertBCustomizedParam(item));
        }
        /* 根据卫星ID对param进行分组 */
        Map<Long, List<BParam>> satelliteIdBParamsMap = allParamList.stream().collect(Collectors.groupingBy(BParam::getSatelliteId));
        satList.forEach(satEty->{
            Long satId = satEty.getId();
            String satKey = SystemGlobalConstant.SAT.concat(satId.toString());
            List<BPackage> pckList = satIdPkgsMap.get(satEty.getId());
            if (CollectionUtil.isEmpty(pckList)) {
                return;
            }
            Map<String, VxeTableVO> pckSelectMap = new HashMap<>();
            VxeTableVO satVo = new VxeTableVO(satEty.getCnName(), satKey);
            Integer satStatus = 0;
            if (userCustomSatMap.containsKey(satId)) {
                satStatus = userCustomSatMap.get(satId);
            }
            satVo.setStatus(satStatus);
            selectList.add(satVo);
            Map<String, String> packNameMaps = new HashMap<>();
            pckList.forEach(pckEty -> {
                String changeId = String.format("%03d", pckSelectMap.size());
                String mark = ObjectUtil.isNotEmpty(pckEty.getCustomizedPackage()) ? "_" : "";
                String sort = ObjectUtil.isNotEmpty(pckEty.getCustomizedPackage()) ? "1_" : "0_";
                String pckName = pckEty.getPkgCode() + mark + pckEty.getPkgDesc();
                VxeTableVO packVo = new VxeTableVO(satVo.getId() + changeId, satVo.getId(), pckName);
                packVo.setCustomized(ObjectUtil.isNotEmpty(pckEty.getCustomizedPackage()));
                pckSelectMap.put(pckEty.getPackageCode(), packVo);
                packNameMaps.put(sort + pckName, pckEty.getPackageCode());
            });
            List<BParam> paramList = satelliteIdBParamsMap.get(satEty.getId());
            if (CollectionUtil.isEmpty(paramList)) {
                return;
            }
            Map<String, List<BParam>> pkgNameBParamsMap = paramList.stream().collect(Collectors.groupingBy(e -> {
                //自定义包
                if (ObjectUtil.isNotEmpty(e.getCustomizedParam())) {
                    return e.getCustomizedParam().getCustomizedPackageId().toString();
                } else {
                    String pkgCode = e.getParaCode().substring(0, 2);
                    VxeTableVO bPackage = pckSelectMap.get(pkgCode);
                    if (bPackage == null) {
                        String label = pkgCode + "_未知包";
                        String changeId = String.format("%03d", pckSelectMap.size());
                        VxeTableVO unPackVo = new VxeTableVO(satVo.getId() + changeId, satVo.getId(), label);
                        pckSelectMap.put(pkgCode, unPackVo);
                        packNameMaps.put("0_" + label, pkgCode);
                    }
                    return pkgCode;
                }
            }));
            packNameMaps.keySet().stream().sorted((a, b) -> {
                String aSort = a.substring(0, 1), bSort = b.substring(0, 1);
                if (aSort.equals(bSort)) {
                    return a.substring(2).compareTo(b.substring(2));
                }
                return aSort.compareTo(bSort);
            }).forEach(curPck -> {
                selectList.add(pckSelectMap.get(packNameMaps.get(curPck)));
            });
            pkgNameBParamsMap.forEach((pckKey, params) -> {
                if (CollectionUtil.isNotEmpty(params)) {
                    selectList.addAll(params.stream().map(
                            param -> {
                                VxeTableVO pckVo = pckSelectMap.get(pckKey);
                                String paramKey = String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, satId, param.getId(), pckVo.isCustomized());
                                Integer status = 0;
                                if (userAddParamSet.contains(paramKey)) {
                                    status = 1;
                                } else if (userRemoveParamSet.contains(paramKey)) {
                                    status = 2;
                                }
                                VxeTableVO paramVo = new VxeTableVO(paramKey, pckVo.getId(), param.getParaCode() + "_" + param.getParaName(), status);
//                                paramVo.setCustomized(pckVo.isCustomized());
                                paramVo.setCustomized(false);
                                return paramVo;
                            }).collect(Collectors.toList()));
                }
            });
        });
        if (queryRole) {
            userRoleParamSet.addAll(roleParamService.getAssignInfoByRoleIds(roleIds));
        }
        if (queryUser) {
            userRoleParamSet.removeAll(userRemoveParamSet);
            userRoleParamSet.addAll(userAddParamSet);
            retMap.put("assignParams", new ArrayList<>(userRoleParamSet));
        }
        retMap.put("assignParams", new ArrayList<>(userRoleParamSet));
        retMap.put("allParams", selectList);
        return CommonResponse.success(retMap);
    }

    /**
     * 参数统计
     */
    @RequestMapping("/getParamTotal")
    public CommonResponse<ParamTotalVo> getParamTotal() {
        List<BSatellite> satelliteList = satelliteService.lambdaQuery()
                .select(BSatellite::getStatus,BSatellite::isError,BSatellite::getConstellationId,BSatellite::getCnName,BSatellite::getLabelName,BSatellite::getLaunchTime,BSatellite::getAvatar,BSatellite::getRetireTime)
                .isNotNull(BSatellite::getLaunchTime).list();
         Long errorCount = satelliteList.stream().filter(item->item.isError()).count();
         Long normalCount = satelliteList.size() - errorCount;
        return CommonResponse.success(ParamTotalVo.builder().errorCount(errorCount.intValue()).exceptionCount(0).normalCount(normalCount.intValue()).warningCount(0).build());
    }

}
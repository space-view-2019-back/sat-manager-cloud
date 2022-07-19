package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.RUserPermission;
import com.ht.cloud.enums.UserPermissionModifyTypeEnum;
import com.ht.cloud.enums.UserPermissionTypeEnum;
import com.ht.cloud.service.*;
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
            List<RUserPermission> userPerList = userPermissionService.getAssignInfoByUserId(userId, UserPermissionTypeEnum.PARAM, satelliteIds);
            //拿自定义的角色参数
            userPerList.stream().collect(Collectors.groupingBy(RUserPermission::getModifyType))
                    .forEach((modifyType, perList) -> {
                        if (UserPermissionModifyTypeEnum.ADD.equals(modifyType)) {
                            perList.forEach(perInfo -> {
                                userAddParamSet.add(String.format(SystemGlobalConstant.SELECT_ID_FMT, perInfo.getSatelliteId(), perInfo.getTypeDesc()));
                            });
                        }
                        if (UserPermissionModifyTypeEnum.REMOVE.equals(modifyType)) {
                            perList.forEach(perInfo -> {
                                userRemoveParamSet.add(String.format(SystemGlobalConstant.SELECT_ID_FMT, perInfo.getSatelliteId(), perInfo.getTypeDesc()));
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
        /* 根据卫星ID对param进行分组 */
        Map<Long, List<BParam>> satelliteIdBParamsMap = paramService.lambdaQuery()
                .select(BParam::getId, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId)
                .in(ArrayUtil.isNotEmpty(satelliteIds), BParam::getSatelliteId, satelliteIds)
                .orderByAsc(BParam::getParaCode).list().stream().collect(Collectors.groupingBy(BParam::getSatelliteId));
        List<BSatellite> satList = satelliteService.lambdaQuery().in(ArrayUtil.isNotEmpty(satelliteIds), BSatellite::getId, satelliteIds).eq(BSatellite::getStatus, true).list();
        Map<Long, BSatellite> idBSatelliteMap = satList.stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
        List<Long> satIdList = satList.stream().map(BSatellite::getId).collect(Collectors.toList());
        Map<Long, List<BPackage>> satIdPkgsMap = packageService.lambdaQuery().in(BPackage::getSatelliteId, satIdList).list().stream().collect(Collectors.groupingBy(BPackage::getSatelliteId));

        idBSatelliteMap.forEach((satId, satEty) -> {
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
            pckList.forEach(pckEty -> {
                String changeId = String.format("%03d", pckSelectMap.size());
                VxeTableVO packVo = new VxeTableVO(satVo.getId() + changeId, satVo.getId(), pckEty.getPkgCode() + pckEty.getPkgDesc());
                pckSelectMap.put(pckEty.getPkgCode(), packVo);
                selectList.add(packVo);
            });
            List<BParam> paramList = satelliteIdBParamsMap.get(satEty.getId());
            if (CollectionUtil.isEmpty(paramList)) {
                return;
            }
            Map<String, List<BParam>> pkgNameBParamsMap = paramList.stream().collect(Collectors.groupingBy(e -> {
                String pkgCode = e.getParaCode().substring(0, 2);
                VxeTableVO bPackage = pckSelectMap.get(pkgCode);
                if (bPackage == null) {
                    String label = pkgCode + "_未知包";
                    String changeId = String.format("%03d", pckSelectMap.size());
                    VxeTableVO unPackVo = new VxeTableVO(satVo.getId() + changeId, satVo.getId(), label);
                    pckSelectMap.put(pkgCode, unPackVo);
                    selectList.add(unPackVo);
                }
                return pkgCode;
            }));
            pkgNameBParamsMap.forEach((pckKey, params) -> {
                if (CollectionUtil.isNotEmpty(params)) {
                    selectList.addAll(params.stream().map(
                            param -> {
                                String paramKey = String.format(SystemGlobalConstant.SELECT_ID_FMT, satId, param.getId());
                                Integer status = 0;
                                if (userAddParamSet.contains(paramKey)) {
                                    status = 1;
                                } else if (userRemoveParamSet.contains(paramKey)) {
                                    status = 2;
                                }
                                return new VxeTableVO(paramKey, pckSelectMap.get(pckKey).getId(), param.getParaCode() + "_" + param.getParaName(), status);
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

}
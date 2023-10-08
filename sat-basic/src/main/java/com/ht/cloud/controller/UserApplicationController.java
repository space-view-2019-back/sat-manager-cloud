package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.permission.AddApplyPermissionDTO;
import com.ht.cloud.model.dto.permission.ApplyPermissionDTO;
import com.ht.cloud.model.dto.permission.QueryUserPermissionDTO;
import com.ht.cloud.model.dto.permission.ShowApplyPermissionDTO;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.*;
import com.ht.cloud.model.vo.VxeTableVO;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.ExtendedStpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("userPermission")
@RefreshScope
public class UserApplicationController {
    @Autowired
    private ISUserService userService;
    @Autowired
    private IBParamService paramService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBPackageService packageService;
    @Autowired
    private IBPermissionApplicationService permissionApplicationService;
    @Autowired
    private IRPermissionApplicationDetailService permissionApplicationDetailService;
    @Autowired
    private IRRoleParamService roleParamService;
    @Autowired
    private IRUserPermissionService userPermissionService;
    @Autowired
    private IRRoleService roleService;
    @Autowired
    private ISMenuResourceService menuResourceService;
    @Autowired
    private IRUserRoleService userRoleService;
    @Autowired
    private ISMenuService menuService;
    @Autowired
    private MenuController menuController;
    @Autowired
    private UserController userController;
    @Autowired
    private IBCustomizedPackageService customizedPackageService;
    @Autowired
    private IBCustomizedParamService customizedParamService;

    /**
     * 用户申请 角色/资源/参数
     *
     * @param dto
     * @param request
     * @return
     */
    @PostMapping("/addApplyPermission")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse<?> addApplyPermission(@Valid @RequestBody AddApplyPermissionDTO dto, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        long count = permissionApplicationService.lambdaQuery()
                .eq(BPermissionApplication::getApplyType, dto.getApplyType())
                .eq(BPermissionApplication::getApplyUserId, userId)
                .eq(BPermissionApplication::getHandleStatus, PermissionApplyStatusEnum.APPLY)
                .count();
        if (count > 0) {
            return CommonResponse.error("存在未审批记录,请等待审批");
        }
        // ID 都是卫星ID+实际ID
        long checkCount;
        Set<Long> satSet = new HashSet<>(), idSet = new HashSet<>();
        dto.getApplyParamList().stream()
                .filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).forEach(item -> {
                    String[] idInfo = item.split("_");
                    satSet.add(Long.parseLong(idInfo[1]));
                    // 跳过对自定义参数的判断
                    if (idInfo.length != 4 || !Boolean.valueOf(idInfo[3])) {
                        idSet.add(Long.parseLong(idInfo[2]));
                    }
                });
        if (CollectionUtil.isEmpty(satSet)) {
            return CommonResponse.error("必须选中申请参数");
        }
        if (CollectionUtil.isNotEmpty(idSet)) {
            switch (dto.getApplyType()) {
                case ROLE:
                    checkCount = roleService.lambdaQuery().in(RRole::getId, idSet).count();
                    break;
                case PARAM_SATELLITE:
                    checkCount = paramService.lambdaQuery().in(BParam::getId, idSet).count();
                    break;
                default:
                    // 资源类型 = 菜单+资源
                    long resourceCount = menuResourceService.lambdaQuery().in(SMenuResource::getId, idSet).count();
                    long menuCount = menuService.lambdaQuery().in(SMenu::getId, idSet).count();
                    checkCount = resourceCount + menuCount;
                    break;
            }
            if (checkCount != idSet.size()) {
                log.error("申请参数ID错误 ,申请数量 {} =》》数据库数量{}", idSet.size(), checkCount);
                return CommonResponse.error("申请参数ID错误，请检查");
            }
        }
        BPermissionApplication perApp = new BPermissionApplication();
        perApp.setApplyTime(LocalDateTime.now());
        perApp.setApplyUserId(userId);
        perApp.setApplyType(dto.getApplyType());
        perApp.setApplyDesc(dto.getApplyDesc());
        perApp.setHandleStatus(PermissionApplyStatusEnum.APPLY);
        permissionApplicationService.save(perApp);

        List<RPermissionApplicationDetail> addEtyList = new ArrayList<>();
        Set<Long> satList = new HashSet<>();
        dto.getApplyParamList().stream()
                .filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).forEach(item -> {
                    String[] idInfo = item.split("_");
                    RPermissionApplicationDetail ety = new RPermissionApplicationDetail();
                    ety.setPermissionApplicationId(perApp.getId());
                    ety.setSatelliteId(Long.parseLong(idInfo[1]));
                    ety.setResourceId(Long.parseLong(idInfo[2]));
                    if (PermissionApplyTypeEnum.PARAM_SATELLITE.equals(dto.getApplyType()) && idInfo.length == 4) {
                        ety.setCustomized(Boolean.valueOf(idInfo[3]));
                    }
                    addEtyList.add(ety);
                    satList.add(ety.getSatelliteId());
                });
        if (CollectionUtil.isNotEmpty(satList)) {
            Set<Long> userSatSet = userService.getSatelliteIds(userId);
            satList.forEach(item -> {
                if (!userSatSet.contains(item)) {
                    RPermissionApplicationDetail ety = new RPermissionApplicationDetail();
                    ety.setPermissionApplicationId(perApp.getId());
                    ety.setResourceId(item);
                    ety.setSatelliteId(item);
                    addEtyList.add(ety);
                }
            });
        }
        permissionApplicationDetailService.saveBatch(addEtyList);
        return CommonResponse.success();
    }

    /**
     * 权限申请列表_用户
     *
     * @param query
     * @param request
     * @return
     */
    @PostMapping("/queryUserList")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse<?> queryUserApplyPermission(@RequestBody QueryUserPermissionDTO query, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        query.setUserId(userId);
        return CommonResponse.success(permissionApplicationService.queryUserApplyPermission(query));
    }


    /**
     * 权限申请列表_管理员
     *
     * @param query
     * @param request
     * @return
     */
    @PostMapping("/queryUserApplyPermissionList")
    @SaCheckPermission(value = "userManagement:display")
    public CommonResponse<?> queryUserApplyPermissionList(@RequestBody QueryUserPermissionDTO query, HttpServletRequest request) {
        return CommonResponse.success(permissionApplicationService.queryUserApplyPermission(query));
    }

    /**
     * 同意申请
     */
    @PostMapping("/applyPermission")
    @SaCheckPermission(value = "userManagement:display")
    public CommonResponse<?> applyPermission(@Valid @RequestBody ApplyPermissionDTO query, HttpServletRequest request) {
        BPermissionApplication appData = permissionApplicationService.lambdaQuery().eq(BPermissionApplication::getId, query.getApplyId()).eq(BPermissionApplication::getHandleStatus, PermissionApplyStatusEnum.APPLY).one();
        if (ObjectUtil.isEmpty(appData)) {
            return CommonResponse.error("记录不存在或已审批");
        }
        switch (query.getStatus()) {
            case REJECT:
                permissionApplicationDetailService.lambdaUpdate().eq(RPermissionApplicationDetail::getPermissionApplicationId, query.getApplyId())
                        .set(RPermissionApplicationDetail::getStatus, false).update();
                break;
            case PORTION_APPROVE:
                // 部分同意
                List<Long> rejectId = query.getRejectList().stream().filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).map(item -> Long.parseLong(item.split("_")[2])).collect(Collectors.toList());
                if (CollectionUtil.isNotEmpty(rejectId)) {
                    permissionApplicationDetailService.lambdaUpdate().eq(RPermissionApplicationDetail::getPermissionApplicationId, query.getApplyId())
                            .in(RPermissionApplicationDetail::getId, rejectId)
                            .set(RPermissionApplicationDetail::getStatus, false).update();
                }
            default:
                break;
        }
        if (CollectionUtil.isNotEmpty(query.getApplyList())) {
            List<Long> approveList = query.getApplyList().stream().filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).map(item -> Long.parseLong(item.split("_")[2])).collect(Collectors.toList());
            if (CollectionUtil.isNotEmpty(approveList)) {
                List<RPermissionApplicationDetail> dtlList = permissionApplicationDetailService.lambdaQuery().eq(RPermissionApplicationDetail::getPermissionApplicationId, query.getApplyId())
                        .in(RPermissionApplicationDetail::getId, approveList).or().list();
                Set<Long> satList = dtlList.stream().map(item -> item.getSatelliteId()).collect(Collectors.toSet());
                List<RPermissionApplicationDetail> satDtlList = permissionApplicationDetailService.lambdaQuery().eq(RPermissionApplicationDetail::getPermissionApplicationId, query.getApplyId())
                        .in(RPermissionApplicationDetail::getResourceId, satList).isNull(RPermissionApplicationDetail::getStatus).list();
                switch (appData.getApplyType()) {
                    case PARAM_SATELLITE:
                        List<RUserPermission> addParamlist = new ArrayList<>();
                        dtlList.forEach(item -> {
                            addParamlist.add(RUserPermission.builder()
                                    .modifyType(UserPermissionModifyTypeEnum.ADD)
                                    .satelliteId(item.getSatelliteId())
                                    .typeDesc(item.getResourceId()).userId(appData.getApplyUserId())
                                    .type(item.isCustomized() ? UserPermissionTypeEnum.CUSTOMIZED_PARAM : UserPermissionTypeEnum.PARAM)
                                    .build());
                        });
                        satDtlList.forEach(item -> {
                            addParamlist.add(RUserPermission.builder()
                                    .modifyType(UserPermissionModifyTypeEnum.ADD)
                                    .satelliteId(item.getSatelliteId())
                                    .typeDesc(null)
                                    .userId(appData.getApplyUserId())
                                    .type(UserPermissionTypeEnum.SATELLITE)
                                    .build());
                            approveList.add(item.getId());
                        });
                        userPermissionService.saveBatch(addParamlist);
                        break;
                    case ROLE:
                        List<RUserRole> addRolelist = new ArrayList<>();
                        dtlList.forEach(item -> {
                            addRolelist.add(RUserRole.builder().status(UserStatusEnum.ENABLED).roleId(item.getResourceId()).userId(appData.getApplyUserId()).build());
                        });
                        userRoleService.saveBatch(addRolelist);
                        break;
                    default:
                        // RESOURCE
                        List<RUserPermission> addResourcelist = new ArrayList<>();
                        dtlList.forEach(item -> {
                            addResourcelist.add(RUserPermission.builder().modifyType(UserPermissionModifyTypeEnum.ADD).satelliteId(item.getSatelliteId()).typeDesc(item.getResourceId()).userId(appData.getApplyUserId()).type(UserPermissionTypeEnum.RESOURCE).build());
                        });
                        userPermissionService.saveBatch(addResourcelist);
                        break;
                }
                permissionApplicationDetailService.lambdaUpdate().eq(RPermissionApplicationDetail::getPermissionApplicationId, query.getApplyId())
                        .in(RPermissionApplicationDetail::getId, approveList).set(RPermissionApplicationDetail::getStatus, true).update();
            }
        }
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        appData.setHandleTime(LocalDateTime.now());
        appData.setHandleUserId(userId);
        appData.setHandleDesc(query.getDescription());
        appData.setHandleStatus(query.getStatus());
        permissionApplicationService.updateById(appData);
        userController.asyncRefreshPermission(appData.getApplyUserId());
        return CommonResponse.success();
    }


    /**
     * 取消申请
     *
     * @param id
     * @param request
     * @return
     */
    @PostMapping("/cancelApply")
    @SaCheckPermission(value = "userProfile:display")
    public CommonResponse<?> cancelApply(@RequestParam(required = true) Long id, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        BPermissionApplication data = permissionApplicationService.lambdaQuery().eq(BPermissionApplication::getId, id)
                .eq(BPermissionApplication::getApplyUserId, userId).eq(BPermissionApplication::getHandleStatus, PermissionApplyStatusEnum.APPLY).one();
        if (ObjectUtil.isEmpty(data)) {
            return CommonResponse.error("该数据无法修改");
        }
        permissionApplicationService.lambdaUpdate().set(BPermissionApplication::getHandleStatus, PermissionApplyStatusEnum.CANCEL).eq(BPermissionApplication::getId, id).update();
        return CommonResponse.success();
    }

    private void putUserParamsInfo(Set<String> srcSet, Long userId, UserPermissionTypeEnum type) {
        List<RUserPermission> userPerList = userPermissionService.getAssignInfoByUserId(userId, type, null);
        // 拿自定义的角色参数
        userPerList.stream().collect(Collectors.groupingBy(RUserPermission::getModifyType))
                .forEach((modifyType, perList) -> {
                    if (UserPermissionModifyTypeEnum.ADD.equals(modifyType)) {
                        perList.forEach(perInfo -> {
                            if (type.equals(UserPermissionTypeEnum.PARAM)) {
                                srcSet.add(String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, perInfo.getSatelliteId(), perInfo.getTypeDesc(), type.equals(UserPermissionTypeEnum.CUSTOMIZED_PARAM)));
                            } else {
                                srcSet.add(perInfo.getSatelliteId().toString());
                            }
                        });
                    }
                    if (UserPermissionModifyTypeEnum.REMOVE.equals(modifyType)) {
                        perList.forEach(perInfo -> {
                            if (type.equals(UserPermissionTypeEnum.PARAM)) {
                                srcSet.remove(String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, perInfo.getSatelliteId(), perInfo.getTypeDesc(), type.equals(UserPermissionTypeEnum.CUSTOMIZED_PARAM)));
                            } else {
                                srcSet.remove(perInfo.getSatelliteId().toString());
                            }
                        });
                    }
                });
    }


    @PostMapping(value = "/showApplyInfo")

    @SaCheckPermission(value = {"userProfile:display", "userManagement:display"}, mode = SaMode.OR)
    public CommonResponse<?> showApplyInfo(@Valid @RequestBody ShowApplyPermissionDTO applyInfo) {
        BPermissionApplication applyPermission = permissionApplicationService.lambdaQuery().eq(BPermissionApplication::getId, applyInfo.getApplyId()).eq(BPermissionApplication::getApplyType, applyInfo.getApplyType()).one();
        if (ObjectUtil.isEmpty(applyPermission)) {
            return CommonResponse.error("ID错误");
        }
        switch (applyInfo.getApplyType()) {
            case PARAM_SATELLITE:
                return showApplyParamInfo(applyPermission);
            case ROLE:
                return showApplyRoleInfo(applyPermission);
            default:
                return showApplyResourceInfo(applyPermission);
        }
    }


    private CommonResponse<?> showApplyParamInfo(BPermissionApplication applyPermission) {
        Long userId = applyPermission.getApplyUserId();
        Map<String, Object> retMap = new HashMap<>();
        Set<String> userRoleSatSet = new HashSet<>();
        Set<String> userRoleParamSet = new HashSet<>();
        Set<String> allRoleParamSet = roleParamService.getAssignInfoByUserId(userId, null);
        allRoleParamSet.stream().forEach(item -> {
            if (SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))) {
                userRoleParamSet.add(item);
            } else {
                userRoleSatSet.add(item);
            }
        });
        // 卫星过滤
        putUserParamsInfo(userRoleSatSet, userId, UserPermissionTypeEnum.SATELLITE);
        // 参数过滤
        putUserParamsInfo(userRoleParamSet, userId, UserPermissionTypeEnum.PARAM);

        Set<Long> satelliteIds = userRoleSatSet.stream().map(item -> Long.parseLong(item.replaceAll(SystemGlobalConstant.SAT, ""))).collect(Collectors.toSet());
        List<VxeTableVO> allTableList = new ArrayList<>();

        // 用户申请参数
        Map<Long, RPermissionApplicationDetail> userApplyParamMap = new HashMap<>();
        // 用户卫星参数
        Map<Long, RPermissionApplicationDetail> userApplySatMap = new HashMap<>();

        permissionApplicationDetailService.lambdaQuery().eq(RPermissionApplicationDetail::getPermissionApplicationId, applyPermission.getId()).list().forEach(item -> {
            if (item.getResourceId().equals(item.getSatelliteId())) {
                userApplySatMap.put(item.getSatelliteId(), item);
            } else {
                userApplyParamMap.put(item.getResourceId(), item);
            }
        });
        satelliteIds.addAll(userApplySatMap.keySet());
        final List<BParam> allParamList = paramService.lambdaQuery()
                .select(BParam::getId, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId)
                .in(ArrayUtil.isNotEmpty(satelliteIds), BParam::getSatelliteId, satelliteIds)
                .orderByAsc(BParam::getParaCode).list();

        List<BSatellite> satList = satelliteService.lambdaQuery().in(ArrayUtil.isNotEmpty(satelliteIds), BSatellite::getId, satelliteIds).eq(BSatellite::getStatus, true).orderByAsc(BSatellite::getId).list();
        Map<Long, BSatellite> idBSatelliteMap = satList.stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
        List<Long> satIdList = satList.stream().map(item -> item.getId()).collect(Collectors.toList());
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
        idBSatelliteMap.forEach((satId, satEty) -> {
            List<BParam> paramList = satelliteIdBParamsMap.get(satEty.getId());
            if (CollectionUtil.isEmpty(paramList)) {
                return;
            }
            String satKey = SystemGlobalConstant.SAT.concat(satId.toString());
            List<BPackage> pckList = satIdPkgsMap.get(satEty.getId());
            if (CollectionUtil.isEmpty(pckList)) {
                return;
            }
            VxeTableVO satVo = new VxeTableVO(satEty.getCnName(), satKey);
            allTableList.add(satVo);
            Map<String, String> packNameMaps = new HashMap<>();
            if (userApplySatMap.containsKey(satId)) {
                RPermissionApplicationDetail satDtal = userApplySatMap.get(satId);
                satVo.setStatus(getAppPerDetailStatus(satDtal));
                satVo.setAliasId(String.format(SystemGlobalConstant.SELECT_RESOURCE_ID_FMT, 0, satDtal.getId()));
            }
            Map<String, Boolean> packTableMap = new HashMap<>();
            List<VxeTableVO> pckTableList = new ArrayList<>();
            Map<String, VxeTableVO> pckSelectMap = new HashMap<>();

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
            Map<String, List<BParam>> pkgNameBParamsMap = paramList.stream().collect(Collectors.groupingBy(e -> {
                // 自定义包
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
                allTableList.add(pckSelectMap.get(packNameMaps.get(curPck)));
            });
            List<VxeTableVO> paramTableList = new ArrayList<>();
            pkgNameBParamsMap.forEach((pckKey, params) -> {
                VxeTableVO pckTable = pckSelectMap.get(pckKey);
                if (CollectionUtil.isNotEmpty(params)) {
                    paramTableList.addAll(params.stream().filter(param -> {
                        if (userApplyParamMap.containsKey(param.getId())) {
                            return true;
                        }
                        String paramKey = String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, satId, param.getId(), ObjectUtil.isNotEmpty(param.getCustomizedParam()));
                        if (userRoleParamSet.contains(paramKey)) {
                            return true;
                        }
                        return false;
                    }).map(
                            param -> {
                                boolean isCustomizedParam = ObjectUtil.isNotEmpty(param.getCustomizedParam());
                                String paramKey = String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, satId, param.getId(), isCustomizedParam), aliasId = null;
                                Integer status = 0;
                                if (userApplyParamMap.containsKey(param.getId())) {
                                    RPermissionApplicationDetail detail = userApplyParamMap.get(param.getId());
                                    status = getAppPerDetailStatus(detail);
                                    aliasId = String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, 0, detail.getId(), ObjectUtil.isNotEmpty(param.getCustomizedParam()));
                                    pckTable.setStatus(status);
                                    satVo.setStatus(status);
                                }
                                packTableMap.put(pckTable.getId(), true);
                                VxeTableVO paramVo = new VxeTableVO(paramKey, aliasId, pckTable.getId(), param.getParaCode() + "_" + param.getParaName(), status);
//                                paramVo.setCustomized(isCustomizedParam);
                                paramVo.setCustomized(false);
                                return paramVo;
                            }).collect(Collectors.toList()));
                }
            });
            allTableList.addAll(pckTableList.stream().filter(item -> packTableMap.get(item.getId()) != null).collect(Collectors.toList()));
            allTableList.addAll(paramTableList);
        });
        retMap.put("assignParams", new ArrayList<>(userRoleParamSet));
        retMap.put("allParams", allTableList);
        retMap.put("assignSatellites", new ArrayList<>(satelliteIds));
        return CommonResponse.success(retMap);
    }

    private int getAppPerDetailStatus(RPermissionApplicationDetail item) {
        return ObjectUtil.isEmpty(item.getStatus()) ? 1 : item.getStatus() ? 2 : 3;
    }


    private CommonResponse<?> showApplyRoleInfo(BPermissionApplication applyPermission) {
        Map<String, Object> retMap = new HashMap<>();
        Long userId = applyPermission.getApplyUserId();
        // 用户已经拥有的角色
        List<String> assignRoleList = roleService.getRoleAssignInfo(userId).stream().map(item -> String.format(SystemGlobalConstant.SELECT_RESOURCE_ID_FMT, item.getSatelliteId(), item.getId())).collect(Collectors.toList());
        // 用户申请角色参数
        Map<Long, RPermissionApplicationDetail> userApplyRoleMap = new HashMap<>();
        permissionApplicationDetailService.lambdaQuery().eq(RPermissionApplicationDetail::getPermissionApplicationId, applyPermission.getId()).list()
                .forEach(item -> {
                    userApplyRoleMap.put(item.getResourceId(), item);
                });
        Map<Long, String> satMap = satelliteService.list().stream().collect(Collectors.toMap(BSatellite::getId, BSatellite::getCnName));
        // 所有角色列表
        List<RRole> allRoleList = roleService.getRoleList();
        Map<Long, List<RRole>> roleGroupMap = allRoleList.stream().collect(Collectors.groupingBy(RRole::getTemplateId));
        Map<Long, String> roleMap = allRoleList.stream().collect(Collectors.toMap(RRole::getTemplateId, RRole::getRoleName, (v1, v2) -> v1));
        List<Long> headerIdList = roleGroupMap.keySet().stream().collect(Collectors.toList());
        headerIdList.sort(Comparator.comparing(a -> a));
        List<VxeTableVO> allSelect = new ArrayList<>();
        Set<String> showTableIdSet = new HashSet<>();
        headerIdList.forEach(roleId -> {
            VxeTableVO mainSeVo = new VxeTableVO(roleMap.get(roleId), roleId.toString());
            allSelect.add(mainSeVo);
            roleGroupMap.get(roleId).stream().sorted(Comparator.comparing(RRole::getSatelliteId)).forEach(item -> {
                String perKey = String.format(SystemGlobalConstant.SELECT_RESOURCE_ID_FMT, item.getSatelliteId(), item.getId()), aliasId = null;
                Integer status = 0;
                if (userApplyRoleMap.containsKey(item.getId())) {
                    RPermissionApplicationDetail detail = userApplyRoleMap.get(item.getId());
                    status = getAppPerDetailStatus(detail);
                    aliasId = String.format(SystemGlobalConstant.SELECT_RESOURCE_ID_FMT, 0, detail.getId());
                    mainSeVo.setStatus(status);
                    showTableIdSet.add(perKey);
                    showTableIdSet.add(mainSeVo.getId());
                }
                if (assignRoleList.contains(perKey)) {
                    showTableIdSet.add(perKey);
                    showTableIdSet.add(mainSeVo.getId());
                }
                VxeTableVO sub = new VxeTableVO(perKey, aliasId, mainSeVo.getId(), satMap.get(item.getSatelliteId()), status);
                allSelect.add(sub);
            });
        });
        retMap.put("allRoles", allSelect.stream().filter(item -> showTableIdSet.contains(item.getId())).collect(Collectors.toList()));
        retMap.put("assignRoles", assignRoleList);
        return CommonResponse.success(retMap);
    }


    private CommonResponse<?> showApplyResourceInfo(BPermissionApplication applyPermission) {
        Map<String, Object> retMap = new HashMap<>();
        Long userId = applyPermission.getApplyUserId();
        // 用户申请资源参数
        Map<String, RPermissionApplicationDetail> userApplyResourceMap = new HashMap<>();
        permissionApplicationDetailService.lambdaQuery().eq(RPermissionApplicationDetail::getPermissionApplicationId, applyPermission.getId()).list()
                .forEach(item -> {
                    String perKey = String.format(SystemGlobalConstant.SELECT_RESOURCE_ID_FMT, item.getSatelliteId(), item.getResourceId());
                    userApplyResourceMap.put(perKey, item);
                });
        Set<String> userRoleRecSet = new HashSet<>();
        Set<String> userSatSet = new HashSet<>();
        Map<String, Integer> userCheckRecMap = new HashMap<>();
        Set<BSatellite> satList = new HashSet<>();
        if (ObjectUtil.isNotEmpty(userId) && ObjectUtil.isNotEmpty(userService.getById(userId))) {
            // 用户拥有的资源权限
            userRoleRecSet = menuResourceService.getAssignInfoByUserId(userId);
            // 用户拥有的卫星权限
            userSatSet = roleParamService.getAssignInfoByUserId(userId, true, null);
            // 用户自定义资源
            menuController.putUserResourceInfo(userCheckRecMap, userRoleRecSet, userId, UserPermissionTypeEnum.RESOURCE);
            // 用户自定义卫星
            menuController.putUserResourceInfo(userCheckRecMap, userSatSet, userId, UserPermissionTypeEnum.SATELLITE);
            List<Long> satIdList = userSatSet.stream().map(item -> Long.valueOf(item.substring(3))).collect(Collectors.toList());
            satList.addAll(satelliteService.lambdaQuery().in(BSatellite::getId, satIdList).list());
        }

        List<VxeTableVO> mainSelectVo = new ArrayList<>();
        menuController.getMenuList(true).getInfo().forEach(mainMenu -> {
            VxeTableVO mainVo = new VxeTableVO(mainMenu.getName(), mainMenu.getId().toString());
            mainSelectVo.add(mainVo);
            menuController.putSelectInfo(userCheckRecMap, satList, mainVo, mainMenu, mainSelectVo);
        });
        Map<String, VxeTableVO> vxeTableMap = mainSelectVo.stream().collect(Collectors.toMap(VxeTableVO::getId, e -> e));
        mainSelectVo.forEach(item -> {
            item.setStatus(0);
            if (userApplyResourceMap.containsKey(item.getId())) {
                RPermissionApplicationDetail detail = userApplyResourceMap.get(item.getId());
                item.setStatus(getAppPerDetailStatus(detail));
                item.setAliasId(String.format(SystemGlobalConstant.SELECT_RESOURCE_ID_FMT, 0, detail.getId()));
                setResourceStatus(vxeTableMap, item.getParentId(), item.getStatus());
            }
        });
        retMap.put("allResource", mainSelectVo);
        retMap.put("assignResource", new ArrayList<>(userRoleRecSet));
        return CommonResponse.success(retMap);
    }

    private void setResourceStatus(Map<String, VxeTableVO> vxeTableMap, String id, Integer status) {
        VxeTableVO vo = vxeTableMap.get(id);
        if (ObjectUtil.isNotEmpty(vo)) {
            vo.setStatus(status);
            if (StrUtil.isNotBlank(vo.getParentId())) {
                setResourceStatus(vxeTableMap, vo.getParentId(), status);
            }
        }
    }

}

package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dto.permission.ApplyPermissionDTO;
import com.ht.cloud.dto.permission.QueryUserPermissionDTO;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BPermissionApplication;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.RPermissionApplicationDetail;
import com.ht.cloud.entity.RRole;
import com.ht.cloud.entity.RRoleResource;
import com.ht.cloud.entity.RUserPermission;
import com.ht.cloud.entity.RUserRole;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.PermissionApplyStatusEnum;
import com.ht.cloud.enums.PermissionApplyTypeEnum;
import com.ht.cloud.enums.UserStatusEnum;
import com.ht.cloud.service.IBConstellationService;
import com.ht.cloud.service.IBPackageService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBPermissionApplicationService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRPermissionApplicationDetailService;
import com.ht.cloud.service.IRRoleParamService;
import com.ht.cloud.service.IRRolePermissionService;
import com.ht.cloud.service.IRRoleResourceService;
import com.ht.cloud.service.IRRoleService;
import com.ht.cloud.service.IRUserParamPermissionService;
import com.ht.cloud.service.IRUserPermissionService;
import com.ht.cloud.service.IRUserRoleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISMenuService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.vo.SelectVo;
import com.ht.cloud.vo.VxeTableVO;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("userPermission")
@RefreshScope
public class UserApplicationController {
    @Autowired
    private IRedisService redisService;

    @Autowired
    private ISUserService userService;

    @Autowired
    private IRUserRoleService userRoleService;

    @Autowired
    private IRRolePermissionService rolePermissionService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private ISMenuService menuService;

    @Autowired
    private IBConstellationService constellationService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IRUserParamPermissionService userParamPermissionService;

    @Autowired
    private IBPackageService packageService;
    
    @Autowired
    private IBPermissionApplicationService permissionApplicationService;
    
    @Autowired
    private IRPermissionApplicationDetailService permissionApplicationDetailService;
    
    @Autowired
    private IRRoleResourceService roleResourceService;
    
    @Autowired
    private IRRoleParamService roleParamService;
    
    @Autowired
    private IRUserPermissionService userPermissionService;
    
    @Autowired
    private IRRoleService rRoleService;

    /**
     * 用户申请 角色/资源/参数
     * 
     * @param dto
     * @param request
     * @return
     */
    @PostMapping("/addApplyPermission")
    public CommonResponse<?> applyPermission(@Valid @RequestBody ApplyPermissionDTO dto,HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        Integer count =  permissionApplicationService.lambdaQuery().eq(BPermissionApplication::getApplyType, dto.getApplyType()).eq(BPermissionApplication::getHandleStatus, PermissionApplyStatusEnum.APPLY).count();
        if(count > 0) {
            return CommonResponse.error("存在未审批记录,请等待审批");
        }
        Integer paramCount = 0;
        
        switch (dto.getApplyType()) {
            case ROLE:
                paramCount = roleResourceService.lambdaQuery().eq(RRoleResource::getId, dto.getApplyParamList()).count();
                
                break;
            case PARAM_SATELLITE:
//                paramCount = roleResourceService.lambdaQuery().eq(RRoleResource::getId, dto.getApplyParamList()).count();
                break;
            default:
                //RESOURCE
                break;
        }
        paramCount = dto.getApplyParamList().size();
        if(paramCount != dto.getApplyParamList().size()) {
            return CommonResponse.error("申请参数ID错误，请检查");
        }
        
        BPermissionApplication perApp = new BPermissionApplication();
        perApp.setApplyTime(LocalDateTime.now());
        perApp.setApplyUserId(userId);
        perApp.setApplyType(dto.getApplyType());
        perApp.setApplyDesc(dto.getApplyDesc());
        perApp.setHandleStatus(PermissionApplyStatusEnum.APPLY);
        permissionApplicationService.save(perApp);
        
        List<RPermissionApplicationDetail> addEtyList = new ArrayList<>();
        
        dto.getApplyParamList().forEach(item->{
            RPermissionApplicationDetail ety = new RPermissionApplicationDetail();
            ety.setPermissionApplicationId(perApp.getId());
            ety.setResourceId(Long.valueOf(item));
            addEtyList.add(ety);
        });
        permissionApplicationDetailService.saveBatch(addEtyList);
        userService.lambdaUpdate().eq(SUser::getStatus, UserStatusEnum.REVIEWING).update();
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
    public CommonResponse<?> queryUserApplyPermission(@RequestBody QueryUserPermissionDTO query,HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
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
    @PostMapping("/queryAllUserList")
    public CommonResponse<?> queryAllUserList(@RequestBody QueryUserPermissionDTO query,HttpServletRequest request) {
        return CommonResponse.success(permissionApplicationService.queryUserApplyPermission(query));
    }
    
    /**
     * 取消申请
     * @param id
     * @param request
     * @return
     */
    @PostMapping("/applyPermission")
    public CommonResponse<?> applyPermission(@Valid @RequestBody QueryUserPermissionDTO query) {
        
        return CommonResponse.success();
    }
    
    
    /**
     * 取消申请
     * @param id
     * @param request
     * @return
     */
    @PostMapping("/cancelApply")
    public CommonResponse<?> cancelApply(@RequestParam(required = true) Long id,HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        BPermissionApplication data =  permissionApplicationService.lambdaQuery().eq(BPermissionApplication::getId, id)
            .eq(BPermissionApplication::getApplyUserId, userId).eq(BPermissionApplication::getHandleStatus, PermissionApplyStatusEnum.APPLY).one();
        if(ObjectUtil.isEmpty(data)) {
            return CommonResponse.error("该数据无法修改");
        }
        permissionApplicationService.lambdaUpdate().set(BPermissionApplication::getHandleStatus, PermissionApplyStatusEnum.CANCEL).eq(BPermissionApplication::getId, id).update();
        return CommonResponse.success();
    }
    
    
    private void putUserParamsInfo(Set<String> srcSet,Long userId,int type) {
        List<RUserPermission> userPerList = userPermissionService.getAssignInfoByUserId(userId,type,null);
        //拿自定义的角色参数
        userPerList.stream().collect(Collectors.groupingBy(RUserPermission::getModifyType))
        .forEach((modifyType,perList)->{
            if(modifyType == 1) {
                perList.forEach(perInfo->{
                    if(type == 3) {
                        srcSet.add(String.format(SystemGlobalConstant.SELECT_ID_FMT,perInfo.getSatelliteId(),perInfo.getTypeDesc()));
                    }else {
                        srcSet.add(perInfo.getSatelliteId().toString());
                    }
                });
            }if(modifyType == 2) {
                perList.forEach(perInfo->{
                    if(type == 3) {
                        srcSet.remove(String.format(SystemGlobalConstant.SELECT_ID_FMT,perInfo.getSatelliteId(),perInfo.getTypeDesc()));
                    }else {
                        srcSet.remove(perInfo.getSatelliteId().toString());
                    }
                });
            }
        });
    }
    
    @PostMapping(value = "/showApplyParamInfo")
    public CommonResponse<?> showApplyParamInfo(@RequestParam(name ="applyId",required = true) Long applyId) {
        BPermissionApplication applyPermission = permissionApplicationService.lambdaQuery().eq(BPermissionApplication::getId, applyId).eq(BPermissionApplication::getApplyType, PermissionApplyTypeEnum.PARAM_SATELLITE).one();
        if(ObjectUtil.isEmpty(applyPermission)) {
            return CommonResponse.error("ID错误");
        }
        Long userId = applyPermission.getApplyUserId();
        Map<String,Object> retMap = new HashMap<>();
        Set<String> userRoleSatSet = new HashSet<>();
        Set<String> userRoleParamSet = new HashSet<>();
        Set<String> allRoleParamSet = roleParamService.getAssignInfoByUserId(userId,null);
        allRoleParamSet.stream().forEach(item->{
            if(SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))) {
                userRoleParamSet.add(item);
            }else {
                userRoleSatSet.add(item);
            }
        });
        //卫星过滤
        putUserParamsInfo(userRoleSatSet, userId, 2);
        //参数过滤
        putUserParamsInfo(userRoleParamSet, userId, 3);
        
        Set<Long> satelliteIds = userRoleSatSet.stream().map(item->Long.parseLong(item.replaceAll(SystemGlobalConstant.SAT, ""))).collect(Collectors.toSet());
        List<VxeTableVO> selectList = new ArrayList<>();
        
        //用户申请参数
        Map<Long,Integer> userApplyParamMap = new HashMap<>();
        //用户卫星参数
        Map<Long,Integer> userApplySatMap = new HashMap<>();
        
        permissionApplicationDetailService.lambdaQuery().eq(RPermissionApplicationDetail::getPermissionApplicationId, applyId).list().forEach(item->{
            if(ObjectUtil.isEmpty(item.getResourceId())) {
                userApplySatMap.put(item.getSatelliteId(), (ObjectUtil.isEmpty(item.getStatus())?1:item.getStatus()?2:3));
            }else {
                userApplyParamMap.put(item.getResourceId(), (ObjectUtil.isEmpty(item.getStatus())?1:item.getStatus()?2:3));
            }
        });
        satelliteIds.addAll(userApplySatMap.keySet());
        /* 根据卫星ID对param进行分组 */
        Map<Long, List<BParam>> satelliteIdBParamsMap = paramService.lambdaQuery()
                .select(BParam::getId, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId)
                .in(ArrayUtil.isNotEmpty(satelliteIds), BParam::getSatelliteId, satelliteIds)
                .orderByAsc(BParam::getParaCode).list().stream().collect(Collectors.groupingBy(BParam::getSatelliteId));
        List<BSatellite> satList = satelliteService.lambdaQuery().in(ArrayUtil.isNotEmpty(satelliteIds),BSatellite::getId,satelliteIds).eq(BSatellite::getStatus, true).list();
        Map<Long, BSatellite> idBSatelliteMap = satList.stream().collect(Collectors.toMap(BSatellite::getId,e->e));
        List<Long>  satIdList =  satList.stream().map(item->item.getId()).collect(Collectors.toList());
        Map<Long, List<BPackage>> satIdPkgsMap = packageService.lambdaQuery().in(BPackage::getSatelliteId, satIdList).list().stream().collect(Collectors.groupingBy(BPackage::getSatelliteId));

        idBSatelliteMap.forEach((satId,satEty)->{
            String satKey = SystemGlobalConstant.SAT.concat(satId.toString());
            List<BPackage> pckList =  satIdPkgsMap.get(satEty.getId());
            if(CollectionUtil.isEmpty(pckList)) {
                return;
            }
            Map<String,VxeTableVO> pckSelectMap = new HashMap<>();
            VxeTableVO satVo =   new VxeTableVO(satEty.getCnName(),satKey);
            selectList.add(satVo);
            if(userApplySatMap.containsKey(satId)) {
                satVo.setStatus(userApplySatMap.get(satId));
            }
            pckList.forEach(pckEty->{
                String changeId = String.format("%03d", pckSelectMap.size());
                VxeTableVO packVo =   new VxeTableVO(satVo.getId()+changeId,satVo.getId(),pckEty.getPkgCode()+pckEty.getPkgDesc());
                pckSelectMap.put(pckEty.getPkgCode(), packVo);
                selectList.add(packVo);
            });
            List<BParam> paramList = satelliteIdBParamsMap.get(satEty.getId());
            if(CollectionUtil.isEmpty(paramList)) {
                return;
            }
            Map<String, List<BParam>> pkgNameBParamsMap = paramList.stream().collect(Collectors.groupingBy(e -> {
                String pkgCode = e.getParaCode().substring(0, 2);
                VxeTableVO bPackage = pckSelectMap.get(pkgCode);
                if (bPackage == null) {
                    String label = pkgCode + "_未知包";
                    String changeId = String.format("%03d", pckSelectMap.size());
                    VxeTableVO unPackVo =   new VxeTableVO(satVo.getId()+changeId,satVo.getId(),label);
                    pckSelectMap.put(pkgCode, unPackVo);
                    selectList.add(unPackVo);
                }
                return pkgCode;
            }));
            pkgNameBParamsMap.forEach((pckKey,params)->{
                if(CollectionUtil.isNotEmpty(params)) {
                    selectList.addAll(params.stream().map(
                        param-> {
                            String paramKey =String.format(SystemGlobalConstant.SELECT_ID_FMT,satId, param.getId());
                            Integer status = 0;
                            if(userApplyParamMap.containsKey(param.getId())) {
                                status = userApplyParamMap.get(param.getId());
                            }
                            return new VxeTableVO(paramKey,pckSelectMap.get(pckKey).getId() ,param.getParaCode()+"_"+param.getParaName(),status);   
                        }).collect(Collectors.toList()));
                }
            });
        });
        retMap.put("assignParams", new ArrayList<>(userRoleParamSet));
        retMap.put("allParams", selectList);
        retMap.put("assignSats", new ArrayList<>(satelliteIds));
        return CommonResponse.success(retMap);
    }
    
    
    
    @PostMapping(value = "/showApplyRoleInfo")
    public CommonResponse<?> showApplyRoleInfo(@RequestParam(name ="applyId",required = true) Long applyId) {
        BPermissionApplication applyPermission = permissionApplicationService.lambdaQuery().eq(BPermissionApplication::getId, applyId).eq(BPermissionApplication::getApplyType, PermissionApplyTypeEnum.ROLE).one();
        if(ObjectUtil.isEmpty(applyPermission)) {
            return CommonResponse.error("ID错误");
        }
        Map<String,Object> retMap = new HashMap<>();
        Long userId = applyPermission.getApplyUserId();
        
        //用户申请角色参数
        Map<Long,Integer> userApplyRoleMap = new HashMap<>();
        permissionApplicationDetailService.lambdaQuery().eq(RPermissionApplicationDetail::getPermissionApplicationId, applyId).list()
            .forEach(item->{
                userApplyRoleMap.put(item.getResourceId(), (ObjectUtil.isEmpty(item.getStatus())?1:item.getStatus()?2:3));
            });
        
        Map<Long,String> satMap =   satelliteService.list().stream().collect(Collectors.toMap(BSatellite::getId, BSatellite::getCnName));
        List<RRole> allRoleList =  rRoleService.getRoleList();
        Map<Long,List<RRole>> roleGroupMap =  allRoleList.stream().collect(Collectors.groupingBy(RRole::getTemplateId));
        Map<Long,String>  roleMap  = allRoleList.stream().collect(Collectors.toMap(RRole::getTemplateId, RRole::getRoleName,(v1,v2)->v1));
        List<Long> headerIdList = roleGroupMap.keySet().stream().collect(Collectors.toList());
        headerIdList.sort(Comparator.comparing(a -> a));
        List<SelectVo> allSelect = new ArrayList<>();
        headerIdList.forEach(roleId->{
            SelectVo mainSeVo = new SelectVo(roleMap.get(roleId),roleId.toString());
            roleGroupMap.get(roleId).forEach(item->{
                mainSeVo.getChildren().add(new SelectVo(satMap.get(item.getSatelliteId()),"ROLE"+item.getId()));
            });
            allSelect.add(mainSeVo);
        });
        retMap.put("allRoles", allSelect);
        retMap.put("assignRoles", new ArrayList<>());
        List<RUserRole> assignRoleList =  userRoleService.lambdaQuery().eq(RUserRole::getUserId, userId).eq(RUserRole::getStatus, UserStatusEnum.ENABLED).list();
        if(CollectionUtil.isNotEmpty(assignRoleList)) {
            retMap.put("assignRoles", assignRoleList.stream().map(item->item.getRoleId()).collect(Collectors.toList()));
        }
        return CommonResponse.success(retMap);
    }
    
}

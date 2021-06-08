package com.ht.cloud.controller;


import com.baomidou.mybatisplus.extension.api.R;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.SPermissionBO;
import com.ht.cloud.entity.SPermission;
import com.ht.cloud.lifeCycle.RunAtStart;
import com.ht.cloud.service.ISPermissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/permission")
public class PermissionController {
    @Autowired
    private ISPermissionService permissionService;
    @Autowired
    private RunAtStart start;

    /**
     * 新增或修改权限
     *
     * @param permission 权限内容
     * @return
     */
    @RequestMapping("/saveOrUpdatePermission")
    public CommonResponse addNewPermission(SPermission permission) {
        /*检查是否有id,有为更新,无为新增*/
        if (null == permission.getId()) {
            //新增权限默认为必选
            permission.setRequiredPermission(true);
            permissionService.save(permission);
        }
        permissionService.lambdaUpdate().eq(SPermission::getId, permission.getId()).update(permission);
        //刷新用户菜单缓存
        start.cacheUserMenu();
        return CommonResponse.success("");
    }

    /**
     * 查询权限及其拥有的菜单信息
     *
     * @return
     */
    @RequestMapping("/queryAllPermissionAndMenu")
    public CommonResponse<Map<Long, List<SPermissionBO>>> queryAllPermissionAndMenu() {
        List<SPermissionBO> permissionBOList = permissionService.queryAllPermissionAndMenu();
        Map<Long, List<SPermissionBO>> map = permissionBOList.stream().collect(Collectors.groupingBy(SPermissionBO::getId));
        return CommonResponse.success(map);
    }

    /**
     * 删除权限
     *
     * @param id
     * @return
     */
    @RequestMapping("/deletePermission")
    public CommonResponse deletePermission(Long id) {
        permissionService.lambdaUpdate().eq(SPermission::getId, id).remove();
        start.cacheUserMenu();
        return CommonResponse.success("");
    }
}

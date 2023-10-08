package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.model.dto.permission.QueryUserPermissionDTO;
import com.ht.cloud.model.entity.BPermissionApplication;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2022-06-10
 */
public interface BPermissionApplicationMapper extends BaseMapper<BPermissionApplication> {

    Page<BPermissionApplication> queryUserApplyPermission(@Param("query") QueryUserPermissionDTO query);

}

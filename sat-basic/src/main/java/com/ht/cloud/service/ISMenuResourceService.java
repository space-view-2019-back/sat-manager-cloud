package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.RUserPermission;
import com.ht.cloud.entity.SMenuResource;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Set;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface ISMenuResourceService extends IService<SMenuResource> {

    List<String> getAssignResourceByRole(List<Long> roleIds, List<Long> satIds);

    Set<String> getAssignInfoByUserId(Long userId);

    List<Long> getResourceId(List<String> codeList);

}

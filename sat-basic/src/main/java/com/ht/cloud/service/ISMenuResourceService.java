package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.dto.user.FixResourceCodeDto;
import com.ht.cloud.model.entity.SMenuResource;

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

    List<FixResourceCodeDto> getFixResourceCodeList();

    void updateResourceCode(List<FixResourceCodeDto> resourceCodeDtoList);

}

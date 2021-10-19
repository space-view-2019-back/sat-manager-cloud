package com.ht.cloud.dao.mapper;

import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.SUser;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2021-06-15
 */
public interface SUserMapper extends BaseMapper<SUser> {
    
    @Select("select array_to_string(array_agg(ur.id),',')"
        + " from r_user_role ur where "
        + " ur.role_id in( select "
            + "distinct(rp.role_id) from "
        + " r_role_permission rp ,s_permission sp where "
        + " sp.permission_code in('sendDirectly','manage')"
        + "and rp.permission_id = sp.id)")
    String getSendDirectlyUser();

}

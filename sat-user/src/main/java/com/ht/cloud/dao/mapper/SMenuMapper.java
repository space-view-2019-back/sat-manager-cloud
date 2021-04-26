package com.ht.cloud.dao.mapper;

import com.ht.cloud.bo.MenuBO;
import com.ht.cloud.entity.SMenu;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface SMenuMapper extends BaseMapper<SMenu> {

    List<MenuBO> getMenuByUserId(Long userId);
}

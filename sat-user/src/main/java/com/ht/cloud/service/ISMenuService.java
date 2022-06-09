package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.vo.SelectVo;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface ISMenuService extends IService<SMenu> {

    List<SMenu> getMenuByUserId(Long userId);

    List<SelectVo> getCatalogueList();
}

package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.SMenu;
import com.ht.cloud.model.vo.SelectVO;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface ISMenuService extends IService<SMenu> {

    List<SelectVO> getCatalogueList();
}

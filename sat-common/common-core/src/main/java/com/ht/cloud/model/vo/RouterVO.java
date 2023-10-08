package com.ht.cloud.model.vo;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * @program: sat-manager-cloud-per
 * @description: 前端路由对象
 * @author: JiachengLai
 * @create: 2022-06-28
 **/

@Data
public class RouterVO {

    /**
     * 路由名称
     */
    private String name;

    /**
     * 路由路径
     */
    private String path;

    /**
     * 路由组件路径
     */
    private String component;

    /**
     * 重定向
     */
    private String redirect;

    /**
     * 子路由
     */
    private List<RouterVO> children;

    /**
     * 路由元信息，含有
     * Boolean satelliteRelated 页面是否进行卫星资源分组
     * Map<String, Integer> resourceCodeMap 路由底下拥有的资源编号
     * Long menuId 当前页面菜单id
     */
    private Map<String, Object> meta;
}

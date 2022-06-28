package com.ht.cloud.vo;

import lombok.Data;

import java.util.List;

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
     * 菜单资源
     */
    private List<String> menuResources;
}

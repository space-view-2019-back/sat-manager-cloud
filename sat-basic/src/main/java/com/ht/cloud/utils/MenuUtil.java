package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.SystemGlobalConstant;

public class MenuUtil {

    public static boolean isRootParent(Long parentId) {
        return ObjectUtil.isEmpty(parentId) || parentId.intValue() == SystemGlobalConstant.TOP_MENU_ID;
    }

}

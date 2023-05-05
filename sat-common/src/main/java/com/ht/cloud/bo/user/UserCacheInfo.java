package com.ht.cloud.bo.user;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.entity.BParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.*;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class UserCacheInfo implements Serializable, Cloneable {

    private static final long serialVersionUID = 1L;

    private Map<Long,UserCacheSatellite> cacheSatelliteMap =   new HashMap<>();

}

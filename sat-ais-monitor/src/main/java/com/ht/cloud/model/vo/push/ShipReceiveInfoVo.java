package com.ht.cloud.model.vo.push;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * <p>
 *
 * </p>
 *
 * @author wh
 * @since 2024-08-08
 */
@Data
@NoArgsConstructor
public class ShipReceiveInfoVo {

    private String name;

    private Integer value;

    public ShipReceiveInfoVo(String name, Integer value) {
        this.name = name;
        this.value = value;
    }
}

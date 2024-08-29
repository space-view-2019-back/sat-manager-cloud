package com.ht.cloud.model.vo.push;

import cn.hutool.core.util.RandomUtil;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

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
public class ShipReceiveDetailVo {

    private String keyName;

    private Long keyId;

    private List<ShipReceiveInfoVo> receiveInfoVoList;

    public ShipReceiveDetailVo(String keyName, Long keyId) {
        this.keyName = keyName;
        this.keyId = keyId;
        this.receiveInfoVoList = new ArrayList<>();
    }

    public void addReceiveInfo() {
        this.receiveInfoVoList.add(new ShipReceiveInfoVo(keyName, RandomUtil.randomInt(1, 800000)));
    }

    public void addReceiveInfo(String desc, Integer value) {
        this.receiveInfoVoList.add(new ShipReceiveInfoVo(keyName + "-" + desc, value));
    }

}

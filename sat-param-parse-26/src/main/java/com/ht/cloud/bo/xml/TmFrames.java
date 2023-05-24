package com.ht.cloud.bo.xml;


import com.ht.cloud.annotation.XmlFiled;
import com.ht.cloud.enums.XmlFiledTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@XmlFiled("TmFrames")
public class TmFrames {

    @XmlFiled(value = "TmFrame",type = XmlFiledTypeEnum.FILED)
    private TmFrame tmFrame;
}

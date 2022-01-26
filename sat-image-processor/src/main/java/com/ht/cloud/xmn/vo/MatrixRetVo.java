 package com.ht.cloud.xmn.vo;

import java.math.BigDecimal;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MatrixRetVo {
     
     List<BigDecimal[]> ret;
     
     List<BigDecimal> ret2;
}

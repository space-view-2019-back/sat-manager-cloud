package com.ht.cloud.model.vo.ef;

import com.ht.cloud.model.entity.BBlockCategory;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
public class EfBlockCategoryVo {

    /**
     * 1-指令块
     * 2-数据块
     */
    private Integer type;

    /**
     * 块种类名称
     */
    private String name;

    /**
     * 某一数据块类型中的指令详情
     */
    private List<EfInstructionBlockVo> instructionBlockList;

    /**
     * 某一指令块类型中的数据块内容类型详情
     */
    private List<EfDataBlockDetailVo> dataBlockList;


    public EfBlockCategoryVo(Integer type, String name) {
        this.type = type;
        this.name = name;
    }

    public static boolean isInsBlock(Integer type) {
        return type == 1;
    }

    public static EfBlockCategoryVo makeVo(BBlockCategory blockCategory) {
        EfBlockCategoryVo blockCategoryVo = new EfBlockCategoryVo(blockCategory.getType(), blockCategory.getName());
        if (EfBlockCategoryVo.isInsBlock(blockCategoryVo.getType())) {
            blockCategoryVo.setInstructionBlockList(new ArrayList<>());
        } else {
            blockCategoryVo.setDataBlockList(new ArrayList<>());
        }
        return blockCategoryVo;
    }

}
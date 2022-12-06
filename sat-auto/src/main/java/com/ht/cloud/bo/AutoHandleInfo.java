package com.ht.cloud.bo;

import com.alibaba.fastjson.JSONArray;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
public class AutoHandleInfo {

    private String title;
    private String url;
    private boolean selected;
    private JSONArray children;
}

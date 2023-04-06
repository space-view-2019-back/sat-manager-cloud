package com.ht.cloud.bo.xml;


import com.ht.cloud.annotation.XmlFiled;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Revision {

    @XmlFiled("Version")
    private String version;

    @XmlFiled("Date")
    private String date;

}

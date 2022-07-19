package com.ht.cloud.util;

import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.beans.Transient;
import java.io.File;
import java.lang.reflect.Field;
import java.util.List;

@Slf4j
public class XmlUtils {


    private static void appendChild(Object data, Document document, Element metadata) throws Exception {
        Field[] fields = data.getClass().getDeclaredFields();
        for (Field field : fields) {
            if (null == field.getAnnotation(Transient.class)) {
                field.setAccessible(true);
                if ("List".equals(field.getType().getSimpleName())) {
                    List<?> dataList = (List<?>) field.get(data);
                    dataList.forEach(subData -> {
                        try {
                            appendChild(subData, document, metadata);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    });
                } else {
                    field.setAccessible(true);
                    Element name = document.createElement(field.getName());
                    name.setTextContent("" + field.get(data));
                    metadata.appendChild(name);
                }
            }
        }
    }


    public static void generateXml(Object data, String path) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder db = factory.newDocumentBuilder();
        Document document = db.newDocument();
        // 不显示standalone="no"
        document.setXmlStandalone(true);
        Element metadata = document.createElement("metadata");
        appendChild(data, document, metadata);
        // 将bookstore节点（已包含book）添加到dom树中
        document.appendChild(metadata);
        // 创建TransformerFactory对象
        TransformerFactory tff = TransformerFactory.newInstance();
        // 创建 Transformer对象
        Transformer tf = tff.newTransformer();
        // 输出内容是否使用换行
        tf.setOutputProperty(OutputKeys.INDENT, "yes");
        // 创建xml文件并写入内容
        log.info("写入xml文件{}", path);
        tf.transform(new DOMSource(document), new StreamResult(new File(path)));
    }

}

package com.scalar.db.dataloader.core.dataimport.task.mapping;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileTable;
import com.scalar.db.dataloader.core.dataimport.controlfile.ControlFileTableFieldMapping;
import java.util.ArrayList;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ImportDataMappingTest { // ImportDataMappingTest类，用于测试ImportDataMapping类的字段映射功能，验证源数据字段到目标数据字段的映射逻辑是否正确

  ControlFileTable controlFilTable; // 成员变量，用于存储控制文件表配置对象，包含命名空间、表名和字段映射关系

  @BeforeEach
  void setup() { // 测试前置方法，在每个测试方法执行前初始化测试数据，创建包含字段映射关系的ControlFileTable对象
    controlFilTable = new ControlFileTable("namespace", "table"); // 创建控制文件表对象，指定命名空间为"namespace"，表名为"table"
    ControlFileTableFieldMapping m1 = new ControlFileTableFieldMapping("source_id", "target_id"); // 创建第一个字段映射对象，将源字段"source_id"映射到目标字段"target_id"
    ControlFileTableFieldMapping m2 =
        new ControlFileTableFieldMapping("source_name", "target_name"); // 创建第二个字段映射对象，将源字段"source_name"映射到目标字段"target_name"
    ControlFileTableFieldMapping m3 =
        new ControlFileTableFieldMapping("source_email", "target_email"); // 创建第三个字段映射对象，将源字段"source_email"映射到目标字段"target_email"
    ArrayList<ControlFileTableFieldMapping> mappingArrayList = new ArrayList<>(); // 创建ArrayList集合，用于临时存储所有字段映射对象
    mappingArrayList.add(m1); // 将第一个字段映射对象添加到集合中
    mappingArrayList.add(m2); // 将第二个字段映射对象添加到集合中
    mappingArrayList.add(m3); // 将第三个字段映射对象添加到集合中
    controlFilTable.getMappings().addAll(mappingArrayList); // 将集合中的所有字段映射对象添加到控制文件表对象的映射列表中
  }

  @Test
  void apply_withValidData_shouldUpdateSourceData() throws JsonProcessingException { // 测试方法，验证ImportDataMapping.apply方法在有效数据情况下是否能正确更新源数据，将源字段值映射到目标字段
    ObjectMapper objectMapper = new ObjectMapper(); // 创建Jackson的ObjectMapper对象，用于处理JSON数据的序列化和反序列化
    ObjectNode source = objectMapper.createObjectNode(); // 创建JSON对象节点，作为源数据容器
    source.put("source_id", "111"); // 在源数据中设置"source_id"字段的值为"111"
    source.put("source_name", "abc"); // 在源数据中设置"source_name"字段的值为"abc"
    source.put("source_email", "sam@dsd.com"); // 在源数据中设置"source_email"字段的值为"sam@dsd.com"
    ImportDataMapping.apply(source, controlFilTable); // 调用ImportDataMapping的apply方法，根据控制文件表的字段映射配置，将源数据中的字段值映射到目标字段
    // Assert changes
    Assertions.assertEquals("111", source.get("target_id").asText()); // 断言验证：源数据的"source_id"字段值"111"已成功映射到"target_id"字段
    Assertions.assertEquals("abc", source.get("target_name").asText()); // 断言验证：源数据的"source_name"字段值"abc"已成功映射到"target_name"字段
    Assertions.assertEquals("sam@dsd.com", source.get("target_email").asText()); // 断言验证：源数据的"source_email"字段值"sam@dsd.com"已成功映射到"target_email"字段
  }
}

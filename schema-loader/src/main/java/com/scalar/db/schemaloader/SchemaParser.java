package com.scalar.db.schemaloader;

import com.google.common.collect.ImmutableMap;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.concurrent.ThreadSafe;

@ThreadSafe // 标记该类为线程安全的，可以在多线程环境下安全使用
public class SchemaParser { // Schema解析器类，负责将JSON格式的schema定义解析为TableSchema对象列表，是schema-loader模块的核心解析组件

  private final JsonObject schemaJson; // 存储从JSON文件或字符串中解析出的schema JSON对象，包含所有表的schema定义信息，final保证不可变性
  private final Map<String, String> options; // 存储schema解析的配置选项，使用ImmutableMap保证线程安全，final保证不可变性

  public SchemaParser(Path jsonFilePath, Map<String, String> options) throws IOException { // 构造函数：从文件路径读取JSON文件并解析为SchemaParser对象，options参数用于配置解析行为
    try (Reader reader = Files.newBufferedReader(jsonFilePath)) { // 使用try-with-resources自动关闭Reader，从指定路径创建缓冲读取器读取JSON文件内容
      schemaJson = JsonParser.parseReader(reader).getAsJsonObject(); // 使用Gson的JsonParser解析Reader中的JSON内容，并将其转换为JsonObject对象存储
    }
    this.options = ImmutableMap.copyOf(options); // 将传入的options参数转换为不可变的ImmutableMap，防止外部修改，保证线程安全
  }

  public SchemaParser(String serializedSchemaJson, Map<String, String> options) { // 构造函数：从JSON字符串直接解析为SchemaParser对象，适用于内存中已有的JSON字符串场景
    schemaJson = JsonParser.parseString(serializedSchemaJson).getAsJsonObject(); // 使用Gson的JsonParser直接解析JSON字符串，并将其转换为JsonObject对象存储
    this.options = ImmutableMap.copyOf(options); // 将传入的options参数转换为不可变的ImmutableMap，防止外部修改，保证线程安全
  }

  public List<TableSchema> parse() { // 核心解析方法：将schemaJson中的所有表定义解析为TableSchema对象列表并返回，是schema加载流程的关键步骤
    List<TableSchema> tableSchemaList = new ArrayList<>(); // 创建ArrayList用于存储解析后的TableSchema对象，ArrayList提供动态数组功能
    for (Map.Entry<String, JsonElement> entry : schemaJson.entrySet()) { // 遍历schemaJson中的所有键值对，每个键代表表名，值代表该表的schema定义JSON对象
      tableSchemaList.add( // 将解析后的TableSchema对象添加到列表中
          new TableSchema(entry.getKey(), entry.getValue().getAsJsonObject(), options)); // 为每个表创建TableSchema对象，传入表名、表的JSON对象和配置选项
    }
    return tableSchemaList; // 返回包含所有表schema定义的TableSchema对象列表，供后续的schema创建和验证流程使用
  }
}
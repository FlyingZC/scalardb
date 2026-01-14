package com.scalar.db.schemaloader; // 导入模式加载器包，包含Schema加载相关的类

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map类，用于创建线程安全的不可变映射
import com.google.gson.JsonElement; // 导入Gson库的JsonElement类，用于表示JSON元素
import com.google.gson.JsonObject; // 导入Gson库的JsonObject类，用于表示JSON对象
import com.google.gson.JsonParser; // 导入Gson库的JsonParser类，用于解析JSON字符串或Reader
import java.io.IOException; // 导入Java IO异常类，用于处理输入输出异常
import java.io.Reader; // 导入Java Reader接口，用于读取字符流
import java.nio.file.Files; // 导入Java NIO的Files类，用于文件操作
import java.nio.file.Path; // 导入Java NIO的Path类，用于表示文件路径
import java.util.ArrayList; // 导入Java的ArrayList类，用于动态数组
import java.util.List; // 导入Java的List接口，用于列表集合
import java.util.Map; // 导入Java的Map接口，用于键值对映射
import javax.annotation.concurrent.ThreadSafe; // 导入并发注解，用于标记线程安全的类

@ThreadSafe // 标记该类为线程安全的，可以在多线程环境下安全使用
public class ImportSchemaParser { // ImportSchemaParser类：负责解析导入的Schema JSON文件，将JSON格式的Schema定义转换为ImportTableSchema对象列表，是Schema加载流程中的核心解析器
  private final JsonObject schemaJson; // 存储解析后的JSON对象，包含完整的Schema定义信息，使用final确保引用不可变
  private final Map<String, String> options; // 存储Schema解析的配置选项，使用ImmutableMap确保线程安全，final保证引用不可变

  public ImportSchemaParser(Path jsonFilePath, Map<String, String> options) throws IOException { // 构造函数：从文件路径加载JSON Schema文件并初始化解析器，参数jsonFilePath是JSON文件的路径，options是解析选项，可能抛出IOException表示文件读取失败
    try (Reader reader = Files.newBufferedReader(jsonFilePath)) { // 使用try-with-resources创建缓冲读取器读取文件内容，确保资源自动关闭
      schemaJson = JsonParser.parseReader(reader).getAsJsonObject(); // 使用Gson解析器将Reader内容解析为JsonObject，存储到schemaJson字段中
    } // try-with-resources自动关闭Reader
    this.options = ImmutableMap.copyOf(options); // 将传入的options参数复制为不可变Map，确保线程安全和不可变性
  } // 构造函数结束

  public ImportSchemaParser(String serializedSchemaJson, Map<String, String> options) { // 构造函数：从序列化的JSON字符串初始化解析器，参数serializedSchemaJson是JSON格式的字符串，options是解析选项
    schemaJson = JsonParser.parseString(serializedSchemaJson).getAsJsonObject(); // 使用Gson解析器将JSON字符串解析为JsonObject，存储到schemaJson字段中
    this.options = ImmutableMap.copyOf(options); // 将传入的options参数复制为不可变Map，确保线程安全和不可变性
  } // 构造函数结束

  public List<ImportTableSchema> parse() { // parse方法：解析schemaJson对象，将每个表的JSON定义转换为ImportTableSchema对象，返回包含所有表Schema的列表
    List<ImportTableSchema> tableSchemaList = new ArrayList<>(); // 创建ArrayList用于存储解析后的ImportTableSchema对象
    for (Map.Entry<String, JsonElement> entry : schemaJson.entrySet()) { // 遍历schemaJson的所有键值对，每个entry代表一个表的定义
      tableSchemaList.add( // 将解析后的ImportTableSchema对象添加到列表中
          new ImportTableSchema(entry.getKey(), entry.getValue().getAsJsonObject(), options)); // 为每个表创建ImportTableSchema对象，entry.getKey()是表名，entry.getValue().getAsJsonObject()是表的JSON定义，options是配置选项
    } // for循环结束，所有表都已处理
    return tableSchemaList; // 返回包含所有ImportTableSchema对象的列表
  } // parse方法结束
} // ImportSchemaParser类结束

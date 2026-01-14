package com.scalar.db.schemaloader.command;

import com.google.common.annotations.VisibleForTesting;
import com.scalar.db.schemaloader.SchemaLoaderException;
import com.scalar.db.schemaloader.SchemaOperator;
import com.scalar.db.schemaloader.SchemaParser;
import com.scalar.db.schemaloader.TableSchema;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import picocli.CommandLine.Option;

public abstract class StorageSpecificCommand { // 抽象基类：为特定存储后端（Cassandra、DynamoDB、JDBC等）提供通用的schema加载命令执行框架，封装了schema文件解析、表创建/删除/修复/变更等核心逻辑，采用模板方法模式，由子类实现getMode()方法来决定具体执行模式
  private static final Logger logger = LoggerFactory.getLogger(StorageSpecificCommand.class); // 日志记录器：用于记录schema加载过程中的关键信息，如schema文件路径、操作执行状态等

  @Option( // Picocli注解：定义命令行选项，用于接收用户输入的schema文件路径
      names = {"-f", "--schema-file"}, // 命令行参数名称，支持短格式-f和长格式--schema-file两种方式
      description = "Path to the schema json file", // 参数描述信息，在帮助信息中显示
      required = true) // 标记为必填参数，用户必须提供该参数才能执行命令
  private Path schemaFile; // schema文件路径：存储用户指定的JSON格式schema定义文件的绝对路径，该文件包含表结构定义（表名、列定义、分区键、聚类键、索引等）

  static class Mode { // 静态内部类：定义schema操作的模式选项，包括删除、修复、变更三种模式，通过命令行参数控制执行不同的schema操作

    @Option( // Picocli注解：定义删除表模式的命令行选项
        names = {"-D", "--delete-all"}, // 命令行参数名称，支持短格式-D和长格式--delete-all
        description = "Delete tables", // 参数描述：删除schema文件中定义的所有表
        defaultValue = "false") // 默认值为false，表示默认不执行删除操作
    boolean deleteTables; // 删除表标志：当该标志为true时，执行删除表操作，会删除schema文件中定义的所有表及其对应的协调表（如果是事务表）

    @Option( // Picocli注解：定义修复表模式的命令行选项
        names = {"--repair-all"}, // 命令行参数名称，仅支持长格式--repair-all
        description = "Repair tables : it repairs the table metadata of existing tables", // 参数描述：修复已存在表的元数据，用于解决表结构与实际存储不一致的问题
        defaultValue = "false") // 默认值为false，表示默认不执行修复操作
    boolean repairTables; // 修复表标志：当该标志为true时，执行表元数据修复操作，会同步schema定义与实际存储的表结构，确保一致性

    @Option( // Picocli注解：定义变更表模式的命令行选项
        names = {"-A", "--alter"}, // 命令行参数名称，支持短格式-A和长格式--alter
        description = // 参数描述：变更表操作，包括添加新列、创建或删除二级索引等，通过比较提供的schema与现有schema来决定执行哪些操作
            "Alter tables : it will add new columns and create/delete secondary index for existing tables. "
                + "It compares the provided table schema to the existing schema to decide which columns need to be added and which indexes need to be created or deleted",
        defaultValue = "false") // 默认值为false，表示默认不执行变更操作
    boolean alterTables; // 变更表标志：当该标志为true时，执行表结构变更操作，支持增量式schema演进，无需删除重建表
  }

  protected void execute(Properties props, Map<String, String> options) // 执行schema加载操作的核心方法，接收数据库连接属性和额外配置选项，根据模式执行创建、删除、修复或变更表的操作，是schema-loader命令流程的主入口
      throws SchemaLoaderException { // 声明可能抛出的异常：schema加载过程中可能发生文件读取失败、数据库操作失败等异常
    logger.info("Schema path: {}", schemaFile); // 记录日志：输出schema文件的路径，便于用户确认正在处理的schema文件

    // Parse the schema file
    SchemaParser parser = getSchemaParser(options); // 获取schema解析器实例：根据存储类型和配置选项创建对应的SchemaParser，用于解析JSON格式的schema文件
    List<TableSchema> tableSchemaList = parser.parse(); // 解析schema文件：调用解析器将JSON文件转换为TableSchema对象列表，每个对象包含一个表的完整定义信息

    // Create or delete tables
    try (SchemaOperator operator = getSchemaOperator(props)) { // 创建schema操作器并使用try-with-resources确保资源释放：SchemaOperator负责执行实际的数据库DDL操作，会建立数据库连接
      boolean hasTransactionTable = // 检查是否存在事务表：通过流式处理判断tableSchemaList中是否包含事务表（需要额外创建协调表来支持分布式事务）
          tableSchemaList.stream().anyMatch(TableSchema::isTransactionTable); // 使用Stream API的anyMatch方法检查是否有任何表的isTransactionTable属性为true

      if (getMode() == null) { // 判断操作模式：如果getMode()返回null，表示没有指定特殊模式，执行默认的创建表操作
        createTables(options, tableSchemaList, operator, hasTransactionTable); // 执行创建表操作：调用createTables方法创建所有定义的表，如果是事务表还会创建协调表
      } else if (getMode().deleteTables) { // 判断是否为删除模式：检查deleteTables标志是否为true
        deleteTables(tableSchemaList, operator, hasTransactionTable); // 执行删除表操作：调用deleteTables方法删除所有定义的表，如果是事务表还会删除协调表
      } else if (getMode().repairTables) { // 判断是否为修复模式：检查repairTables标志是否为true
        repairTables(options, tableSchemaList, operator, hasTransactionTable); // 执行修复表操作：调用repairTables方法修复表元数据，如果是事务表还会修复协调表
      } else if (getMode().alterTables) { // 判断是否为变更模式：检查alterTables标志是否为true
        operator.alterTables(tableSchemaList, options); // 执行变更表操作：直接调用SchemaOperator的alterTables方法，执行增量式schema变更操作
      }
    } // try-with-resources自动关闭SchemaOperator，释放数据库连接等资源
  }

  private void createTables( // 创建表方法：根据schema定义创建所有表，包括普通表和事务表的协调表
      Map<String, String> options, // 额外配置选项：传递给createCoordinatorTables方法，用于创建协调表时可能需要的特定配置
      List<TableSchema> tableSchemaList, // 表schema列表：包含所有需要创建的表的定义信息
      SchemaOperator operator, // schema操作器：负责执行实际的DDL操作
      boolean hasTransactionTable) // 是否包含事务表的标志：用于决定是否需要创建协调表
      throws SchemaLoaderException { // 声明可能抛出的异常：创建表过程中可能发生数据库操作失败
    operator.createTables(tableSchemaList); // 创建普通表：调用SchemaOperator的createTables方法，根据tableSchemaList中的定义创建所有表
    if (hasTransactionTable) { // 检查是否需要创建协调表：如果存在事务表，需要额外创建协调表来支持分布式事务的一致性协议
      operator.createCoordinatorTables(options); // 创建协调表：调用SchemaOperator的createCoordinatorTables方法，创建用于存储事务元数据的协调表（如state、commit等表）
    }
  }

  private void deleteTables( // 删除表方法：根据schema定义删除所有表，包括普通表和事务表的协调表
      List<TableSchema> tableSchemaList, // 表schema列表：包含所有需要删除的表的定义信息
      SchemaOperator operator, // schema操作器：负责执行实际的DDL操作
      boolean hasTransactionTable) // 是否包含事务表的标志：用于决定是否需要删除协调表
      throws SchemaLoaderException { // 声明可能抛出的异常：删除表过程中可能发生数据库操作失败
    operator.deleteTables(tableSchemaList); // 删除普通表：调用SchemaOperator的deleteTables方法，根据tableSchemaList中的定义删除所有表
    if (hasTransactionTable) { // 检查是否需要删除协调表：如果存在事务表，需要额外删除协调表
      operator.dropCoordinatorTables(); // 删除协调表：调用SchemaOperator的dropCoordinatorTables方法，删除所有事务相关的协调表
    }
  }

  private void repairTables( // 修复表方法：修复已存在表的元数据，确保表结构与schema定义一致，包括普通表和事务表的协调表
      Map<String, String> options, // 额外配置选项：传递给repairCoordinatorTables方法，用于修复协调表时可能需要的特定配置
      List<TableSchema> tableSchemaList, // 表schema列表：包含所有需要修复的表的定义信息
      SchemaOperator operator, // schema操作器：负责执行实际的DDL操作
      boolean hasTransactionTable) // 是否包含事务表的标志：用于决定是否需要修复协调表
      throws SchemaLoaderException { // 声明可能抛出的异常：修复表过程中可能发生数据库操作失败
    operator.repairTables(tableSchemaList); // 修复普通表：调用SchemaOperator的repairTables方法，根据tableSchemaList中的定义修复表元数据
    if (hasTransactionTable) { // 检查是否需要修复协调表：如果存在事务表，需要额外修复协调表
      operator.repairCoordinatorTables(options); // 修复协调表：调用SchemaOperator的repairCoordinatorTables方法，修复事务相关的协调表元数据
    }
  }

  @VisibleForTesting // 测试可见性注解：标记该方法为测试可见，允许单元测试直接调用该方法进行测试
  SchemaParser getSchemaParser(Map<String, String> options) throws SchemaLoaderException { // 获取schema解析器：根据schema文件路径和配置选项创建SchemaParser实例，用于解析JSON格式的schema定义文件
    try { // 尝试创建SchemaParser实例
      return new SchemaParser(schemaFile, options); // 创建SchemaParser：传入schema文件路径和配置选项，初始化解析器
    } catch (IOException e) { // 捕获IO异常：当schema文件读取失败时抛出IOException
      throw new SchemaLoaderException( // 转换为SchemaLoaderException：将底层IO异常包装为业务异常，提供更清晰的错误信息
          "Reading the schema file failed. File: " + schemaFile.toAbsolutePath(), e); // 构造异常消息：包含失败的文件路径和原始异常信息，便于问题排查
    }
  }

  @VisibleForTesting // 测试可见性注解：标记该方法为测试可见，允许单元测试直接调用该方法进行测试
  SchemaOperator getSchemaOperator(Properties props) { // 获取schema操作器：根据数据库连接属性创建SchemaOperator实例，用于执行实际的DDL操作
    return new SchemaOperator(props); // 创建SchemaOperator：传入数据库连接属性，初始化操作器，操作器会根据属性建立与存储后端的连接
  }

  abstract Mode getMode(); // 抽象方法：获取当前的操作模式，由子类实现以决定执行创建、删除、修复还是变更操作，体现了模板方法模式的设计
}

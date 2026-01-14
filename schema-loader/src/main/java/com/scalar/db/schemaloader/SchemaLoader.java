package com.scalar.db.schemaloader;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.ImmutableList;
import com.google.gson.JsonParseException;
import com.scalar.db.schemaloader.command.CassandraCommand;
import com.scalar.db.schemaloader.command.CosmosCommand;
import com.scalar.db.schemaloader.command.DynamoCommand;
import com.scalar.db.schemaloader.command.JdbcCommand;
import com.scalar.db.schemaloader.command.SchemaLoaderCommand;
import com.scalar.db.schemaloader.util.either.Either;
import com.scalar.db.schemaloader.util.either.Left;
import com.scalar.db.schemaloader.util.either.Right;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import javax.annotation.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import picocli.CommandLine;

public class SchemaLoader { // SchemaLoader是ScalarDB模式加载器的主入口类，负责加载、卸载、修复和修改数据库表结构，支持多种存储后端（Cassandra、Cosmos、DynamoDB、JDBC等）
  private static final Logger logger = LoggerFactory.getLogger(SchemaLoader.class); // 日志记录器，用于记录模式加载过程中的信息和错误

  private static final ImmutableList<String> STORAGE_SPECIFIC_OPTION_LIST = // 存储特定选项列表，包含已弃用的特定存储后端命令行选项（--cassandra、--cosmos、--dynamo、--jdbc），这些选项将在5.0.0版本中移除
      ImmutableList.<String>builder()
          .add("--cassandra")
          .add("--cosmos")
          .add("--dynamo")
          .add("--jdbc")
          .build();

  public static void main(String... args) { // 主方法，程序入口点，接收命令行参数并调用内部方法执行模式加载操作
    System.exit(mainInternal(args)); // 调用内部方法并使用返回值作为进程退出码
  }

  @VisibleForTesting
  static int mainInternal(String... args) { // 内部主方法，处理命令行参数并执行相应的模式加载命令，返回退出码供测试使用
    Object command = null; // 命令对象，根据参数识别要执行的命令（SchemaLoaderCommand或特定存储后端的命令）
    String[] commandArgs = args; // 命令行参数数组，可能被过滤掉存储特定选项
    for (String arg : args) { // 遍历所有命令行参数
      command = getCommand(arg); // 根据参数获取对应的命令对象
      if (command != null) { // 如果找到了匹配的命令
        if (STORAGE_SPECIFIC_OPTION_LIST.contains(arg)) { // 检查是否是已弃用的存储特定选项
          logger.warn( // 记录警告日志，提示用户这些选项已弃用
              "Storage-specific options (--cassandra, --cosmos, --dynamo, --jdbc) "
                  + "are deprecated and will be removed in 5.0.0. Please use "
                  + "the --config option along with your config file instead");
          // Remove the storage specific option from args
          commandArgs = Arrays.stream(args).filter(a -> !a.equals(arg)).toArray(String[]::new); // 从参数数组中过滤掉存储特定选项
        }
        break; // 找到命令后退出循环
      }
    }

    if (command != null) { // 如果成功识别到命令
      return new CommandLine(command).execute(commandArgs); // 使用Picocli库执行命令并返回退出码
    } else { // 如果没有识别到有效命令
      logger.error( // 记录错误日志，提示用户必须指定配置选项或存储特定选项
          "Need to specify either --config <configPath> or --cassandra or --cosmos or --dynamo or --jdbc");
      return 1; // 返回错误退出码1
    }
  }

  @Nullable
  private static Object getCommand(String arg) { // 根据命令行参数获取对应的命令对象，支持配置文件和存储特定选项两种方式
    if (arg.equals("--config") // 检查是否是--config选项
        || arg.startsWith("--config=") // 或以--config=开头
        || arg.equals("-c") // 或是-c简写
        || arg.startsWith("-c=")) { // 或以-c=开头
      return new SchemaLoaderCommand(); // 返回通用的SchemaLoaderCommand对象
    }

    switch (arg) { // 使用switch处理存储特定选项
      case "--cassandra": // 如果是Cassandra选项
        return new CassandraCommand(); // 返回Cassandra专用命令对象
      case "--cosmos": // 如果是Cosmos选项
        return new CosmosCommand(); // 返回Cosmos专用命令对象
      case "--dynamo": // 如果是DynamoDB选项
        return new DynamoCommand(); // 返回DynamoDB专用命令对象
      case "--jdbc": // 如果是JDBC选项
        return new JdbcCommand(); // 返回JDBC专用命令对象
      default: // 默认情况
        return null; // 返回null表示未识别的选项
    }
  }

  /**
   * Creates tables defined in the schema file.
   *
   * @param configProperties ScalarDB config properties.
   * @param schemaFilePath path to schema file.
   * @param options specific options for creating tables.
   * @param createCoordinatorTables create coordinator tables or not.
   * @param createReplicationTables create replication tables or not.
   * @throws SchemaLoaderException thrown when creating tables fails.
   */
  public static void load( // load方法的重载版本，使用Properties对象作为配置，创建模式文件中定义的表，可选择创建协调器表和复制表
      Properties configProperties, // ScalarDB配置属性对象，包含数据库连接信息和配置参数
      @Nullable Path schemaFilePath, // 模式文件路径，可以为null，null表示不加载用户定义的表
      Map<String, String> options, // 创建表的特定选项，如存储后端特定的配置参数
      boolean createCoordinatorTables, // 是否创建协调器表，协调器表用于分布式事务协调
      boolean createReplicationTables) // 是否创建复制表，复制表用于数据复制功能
      throws SchemaLoaderException { // 抛出SchemaLoaderException表示模式加载失败
    Either<Path, Properties> config = new Right<>(configProperties); // 使用Either的Right分支包装Properties配置对象
    Either<Path, String> schema = new Left<>(schemaFilePath); // 使用Either的Left分支包装模式文件路径
    load(config, schema, options, createCoordinatorTables, createReplicationTables); // 调用内部load方法执行实际的表创建操作
  }

  /**
   * Creates tables defined in the schema file.
   *
   * @param configFilePath path to ScalarDB config file.
   * @param schemaFilePath path to schema file.
   * @param options specific options for creating tables.
   * @param createCoordinatorTables create coordinator tables or not.
   * @param createReplicationTables create replication tables or not.
   * @throws SchemaLoaderException thrown when creating tables fails.
   */
  public static void load( // load方法的重载版本，使用配置文件路径，创建模式文件中定义的表
      Path configFilePath, // ScalarDB配置文件路径
      @Nullable Path schemaFilePath, // 模式文件路径，可以为null
      Map<String, String> options, // 创建表的特定选项
      boolean createCoordinatorTables, // 是否创建协调器表
      boolean createReplicationTables) // 是否创建复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Left<>(configFilePath); // 使用Either的Left分支包装配置文件路径
    Either<Path, String> schema = new Left<>(schemaFilePath); // 使用Either的Left分支包装模式文件路径
    load(config, schema, options, createCoordinatorTables, createReplicationTables); // 调用内部load方法
  }

  /**
   * Creates tables defined in the schema.
   *
   * @param configProperties ScalarDB config properties.
   * @param serializedSchemaJson serialized json string schema.
   * @param options specific options for creating tables.
   * @param createCoordinatorTables create coordinator tables or not.
   * @param createReplicationTables create replication tables or not.
   * @throws SchemaLoaderException thrown when creating tables fails.
   */
  public static void load( // load方法的重载版本，使用Properties配置和JSON字符串模式
      Properties configProperties, // ScalarDB配置属性对象
      @Nullable String serializedSchemaJson, // 序列化的JSON字符串模式，可以为null
      Map<String, String> options, // 创建表的特定选项
      boolean createCoordinatorTables, // 是否创建协调器表
      boolean createReplicationTables) // 是否创建复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Right<>(configProperties); // 使用Either的Right分支包装Properties配置
    Either<Path, String> schema = new Right<>(serializedSchemaJson); // 使用Either的Right分支包装JSON字符串模式
    load(config, schema, options, createCoordinatorTables, createReplicationTables); // 调用内部load方法
  }

  /**
   * Creates tables defined in the schema.
   *
   * @param configFilePath path to ScalarDB config file.
   * @param serializedSchemaJson serialized json string schema.
   * @param options specific options for creating tables.
   * @param createCoordinatorTables create coordinator tables or not.
   * @param createReplicationTables create replication tables or not.
   * @throws SchemaLoaderException thrown when creating tables fails.
   */
  public static void load( // load方法的重载版本，使用配置文件路径和JSON字符串模式
      Path configFilePath, // ScalarDB配置文件路径
      @Nullable String serializedSchemaJson, // 序列化的JSON字符串模式
      Map<String, String> options, // 创建表的特定选项
      boolean createCoordinatorTables, // 是否创建协调器表
      boolean createReplicationTables) // 是否创建复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Left<>(configFilePath); // 使用Either的Left分支包装配置文件路径
    Either<Path, String> schema = new Right<>(serializedSchemaJson); // 使用Either的Right分支包装JSON字符串模式
    load(config, schema, options, createCoordinatorTables, createReplicationTables); // 调用内部load方法
  }

  /**
   * Creates tables defined in the schema file.
   *
   * @param config ScalarDB config.
   * @param schema schema definition.
   * @param options specific options for creating tables.
   * @param createCoordinatorTables create coordinator tables or not.
   * @param createReplicationTables create replication tables or not.
   * @throws SchemaLoaderException thrown when creating tables fails.
   */
  private static void load( // 内部load方法，实际执行表创建操作的核心实现
      Either<Path, Properties> config, // 使用Either类型包装的配置，可以是文件路径或Properties对象
      Either<Path, String> schema, // 使用Either类型包装的模式，可以是文件路径或JSON字符串
      Map<String, String> options, // 创建表的特定选项
      boolean createCoordinatorTables, // 是否创建协调器表
      boolean createReplicationTables) // 是否创建复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    // Parse the schema
    List<TableSchema> tableSchemaList = getTableSchemaList(schema, options); // 解析模式文件或JSON字符串，获取表结构列表

    // Create tables
    try (SchemaOperator operator = getSchemaOperator(config)) { // 使用try-with-resources获取SchemaOperator并确保资源释放
      operator.createTables(tableSchemaList); // 调用SchemaOperator创建用户定义的表
      if (createCoordinatorTables) { // 如果需要创建协调器表
        operator.createCoordinatorTables(options); // 调用SchemaOperator创建协调器表
      }
      if (createReplicationTables) { // 如果需要创建复制表
        operator.createReplicationTables(options); // 调用SchemaOperator创建复制表
      }
    } // SchemaOperator自动关闭，释放数据库连接等资源
  }

  /**
   * Delete tables defined in the schema file.
   *
   * @param configProperties ScalarDB config properties.
   * @param schemaFilePath path to schema file.
   * @param deleteCoordinatorTables delete coordinator tables or not.
   * @param deleteReplicationTables delete replication tables or not.
   * @throws SchemaLoaderException thrown when deleting tables fails.
   */
  public static void unload( // unload方法的重载版本，使用Properties配置，删除模式文件中定义的表
      Properties configProperties, // ScalarDB配置属性对象
      @Nullable Path schemaFilePath, // 模式文件路径，可以为null
      boolean deleteCoordinatorTables, // 是否删除协调器表
      boolean deleteReplicationTables) // 是否删除复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Right<>(configProperties); // 使用Either的Right分支包装Properties配置
    Either<Path, String> schema = new Left<>(schemaFilePath); // 使用Either的Left分支包装模式文件路径
    unload(config, schema, deleteCoordinatorTables, deleteReplicationTables); // 调用内部unload方法
  }

  /**
   * Delete tables defined in the schema file.
   *
   * @param configFilePath path to ScalarDB config file.
   * @param schemaFilePath path to schema file.
   * @param deleteCoordinatorTables delete coordinator tables or not.
   * @param deleteReplicationTables delete replication tables or not.
   * @throws SchemaLoaderException thrown when deleting tables fails.
   */
  public static void unload( // unload方法的重载版本，使用配置文件路径，删除模式文件中定义的表
      Path configFilePath, // ScalarDB配置文件路径
      @Nullable Path schemaFilePath, // 模式文件路径
      boolean deleteCoordinatorTables, // 是否删除协调器表
      boolean deleteReplicationTables) // 是否删除复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Left<>(configFilePath); // 使用Either的Left分支包装配置文件路径
    Either<Path, String> schema = new Left<>(schemaFilePath); // 使用Either的Left分支包装模式文件路径
    unload(config, schema, deleteCoordinatorTables, deleteReplicationTables); // 调用内部unload方法
  }

  /**
   * Delete tables defined in the schema.
   *
   * @param configProperties ScalarDB config properties.
   * @param serializedSchemaJson serialized json string schema.
   * @param deleteCoordinatorTables delete coordinator tables or not.
   * @param deleteReplicationTables delete replication tables or not.
   * @throws SchemaLoaderException thrown when deleting tables fails.
   */
  public static void unload( // unload方法的重载版本，使用Properties配置和JSON字符串模式
      Properties configProperties, // ScalarDB配置属性对象
      @Nullable String serializedSchemaJson, // 序列化的JSON字符串模式
      boolean deleteCoordinatorTables, // 是否删除协调器表
      boolean deleteReplicationTables) // 是否删除复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Right<>(configProperties); // 使用Either的Right分支包装Properties配置
    Either<Path, String> schema = new Right<>(serializedSchemaJson); // 使用Either的Right分支包装JSON字符串模式
    unload(config, schema, deleteCoordinatorTables, deleteReplicationTables); // 调用内部unload方法
  }

  /**
   * Delete tables defined in the schema.
   *
   * @param configFilePath path to ScalarDB config file.
   * @param serializedSchemaJson serialized json string schema.
   * @param deleteCoordinatorTables delete coordinator tables or not.
   * @param deleteReplicationTables delete replication tables or not.
   * @throws SchemaLoaderException thrown when deleting tables fails.
   */
  public static void unload( // unload方法的重载版本，使用配置文件路径和JSON字符串模式
      Path configFilePath, // ScalarDB配置文件路径
      @Nullable String serializedSchemaJson, // 序列化的JSON字符串模式
      boolean deleteCoordinatorTables, // 是否删除协调器表
      boolean deleteReplicationTables) // 是否删除复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Left<>(configFilePath); // 使用Either的Left分支包装配置文件路径
    Either<Path, String> schema = new Right<>(serializedSchemaJson); // 使用Either的Right分支包装JSON字符串模式
    unload(config, schema, deleteCoordinatorTables, deleteReplicationTables); // 调用内部unload方法
  }

  /**
   * Delete tables defined in the schema.
   *
   * @param config ScalarDB config.
   * @param schema schema definition.
   * @param deleteCoordinatorTables delete coordinator tables or not.
   * @param deleteReplicationTables delete replication tables or not.
   * @throws SchemaLoaderException thrown when deleting tables fails.
   */
  private static void unload( // 内部unload方法，实际执行表删除操作的核心实现
      Either<Path, Properties> config, // 使用Either类型包装的配置
      Either<Path, String> schema, // 使用Either类型包装的模式
      boolean deleteCoordinatorTables, // 是否删除协调器表
      boolean deleteReplicationTables) // 是否删除复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    // Parse the schema
    List<TableSchema> tableSchemaList = getTableSchemaList(schema, Collections.emptyMap()); // 解析模式获取表结构列表，使用空Map作为选项

    // Delete tables
    try (SchemaOperator operator = getSchemaOperator(config)) { // 使用try-with-resources获取SchemaOperator
      operator.deleteTables(tableSchemaList); // 调用SchemaOperator删除用户定义的表
      if (deleteCoordinatorTables) { // 如果需要删除协调器表
        operator.dropCoordinatorTables(); // 调用SchemaOperator删除协调器表
      }
      if (deleteReplicationTables) { // 如果需要删除复制表
        operator.dropReplicationTables(); // 调用SchemaOperator删除复制表
      }
    } // SchemaOperator自动关闭
  }

  /**
   * Repair namespaces and tables defined in the schema that are in an unknown state, such as the
   * namespace or table exists in the underlying storage but not its ScalarDB metadata or vice
   * versa. This will re-create the namespaces, the tables, the secondary indexes, and their
   * metadata if necessary.
   *
   * @param configProperties ScalarDB config properties
   * @param serializedSchemaJson serialized json string schema.
   * @param options specific options for repairing.
   * @param repairCoordinatorTable repair coordinator tables or not.
   * @param repairReplicationTable repair replication tables or not.
   * @throws SchemaLoaderException thrown when repairing fails.
   */
  public static void repairAll( // repairAll方法的重载版本，使用Properties配置和JSON字符串模式，修复处于未知状态的命名空间和表
      Properties configProperties, // ScalarDB配置属性对象
      String serializedSchemaJson, // 序列化的JSON字符串模式
      Map<String, String> options, // 修复的特定选项
      boolean repairCoordinatorTable, // 是否修复协调器表
      boolean repairReplicationTable) // 是否修复复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Right<>(configProperties); // 使用Either的Right分支包装Properties配置
    Either<Path, String> schema = new Right<>(serializedSchemaJson); // 使用Either的Right分支包装JSON字符串模式
    repairAll(config, schema, options, repairCoordinatorTable, repairReplicationTable); // 调用内部repairAll方法
  }

  /**
   * Repair namespaces and tables defined in the schema that are in an unknown state, such as the
   * namespace or table exists in the underlying storage but not its ScalarDB metadata or vice
   * versa. This will re-create the namespaces, the tables, the secondary indexes, and their
   * metadata if necessary.
   *
   * @param configProperties ScalarDB properties.
   * @param schemaPath path to the schema file.
   * @param options specific options for repairing.
   * @param repairCoordinatorTable repair coordinator tables or not.
   * @param repairReplicationTable repair replication tables or not.
   * @throws SchemaLoaderException thrown when repairing fails.
   */
  public static void repairAll( // repairAll方法的重载版本，使用Properties配置和模式文件路径
      Properties configProperties, // ScalarDB配置属性对象
      Path schemaPath, // 模式文件路径
      Map<String, String> options, // 修复的特定选项
      boolean repairCoordinatorTable, // 是否修复协调器表
      boolean repairReplicationTable) // 是否修复复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Right<>(configProperties); // 使用Either的Right分支包装Properties配置
    Either<Path, String> schema = new Left<>(schemaPath); // 使用Either的Left分支包装模式文件路径
    repairAll(config, schema, options, repairCoordinatorTable, repairReplicationTable); // 调用内部repairAll方法
  }

  /**
   * Repair namespaces and tables defined in the schema that are an unknown state, such as the
   * namespace or table exists in the underlying storage but not its ScalarDB metadata or vice
   * versa. This will re-create the namespaces, the tables, the secondary indexes, and their
   * metadata if necessary.
   *
   * @param configPath path to the ScalarDB config.
   * @param serializedSchemaJson serialized json string schema.
   * @param options specific options for repairing.
   * @param repairCoordinatorTable repair coordinator tables or not.
   * @param repairReplicationTable repair replication tables or not.
   * @throws SchemaLoaderException thrown when repairing fails.
   */
  public static void repairAll( // repairAll方法的重载版本，使用配置文件路径和JSON字符串模式
      Path configPath, // ScalarDB配置文件路径
      String serializedSchemaJson, // 序列化的JSON字符串模式
      Map<String, String> options, // 修复的特定选项
      boolean repairCoordinatorTable, // 是否修复协调器表
      boolean repairReplicationTable) // 是否修复复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Left<>(configPath); // 使用Either的Left分支包装配置文件路径
    Either<Path, String> schema = new Right<>(serializedSchemaJson); // 使用Either的Right分支包装JSON字符串模式
    repairAll(config, schema, options, repairCoordinatorTable, repairReplicationTable); // 调用内部repairAll方法
  }

  /**
   * Repair namespaces and tables defined in the schema that are in an unknown state, such as the
   * namespace or table exists in the underlying storage but not its ScalarDB metadata or vice
   * versa. This will re-create the namespaces, the tables, the secondary indexes, and their
   * metadata if necessary.
   *
   * @param configPath path to the ScalarDB config.
   * @param schemaPath path to the schema file.
   * @param options specific options for repairing.
   * @param repairCoordinatorTable repair coordinator tables or not.
   * @param repairReplicationTable repair replication tables or not.
   * @throws SchemaLoaderException thrown when repairing fails.
   */
  public static void repairAll( // repairAll方法的重载版本，使用配置文件路径和模式文件路径
      Path configPath, // ScalarDB配置文件路径
      Path schemaPath, // 模式文件路径
      Map<String, String> options, // 修复的特定选项
      boolean repairCoordinatorTable, // 是否修复协调器表
      boolean repairReplicationTable) // 是否修复复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Left<>(configPath); // 使用Either的Left分支包装配置文件路径
    Either<Path, String> schema = new Left<>(schemaPath); // 使用Either的Left分支包装模式文件路径
    repairAll(config, schema, options, repairCoordinatorTable, repairReplicationTable); // 调用内部repairAll方法
  }

  /**
   * Repair namespaces and tables defined in the schema file.
   *
   * @param config ScalarDB config
   * @param schema schema.
   * @param options specific options for repairing.
   * @param repairCoordinatorTable repair coordinator tables or not.
   * @param repairReplicationTable repair replication tables or not.
   * @throws SchemaLoaderException thrown when repairing fails.
   */
  private static void repairAll( // 内部repairAll方法，实际执行修复操作的核心实现
      Either<Path, Properties> config, // 使用Either类型包装的配置
      Either<Path, String> schema, // 使用Either类型包装的模式
      Map<String, String> options, // 修复的特定选项
      boolean repairCoordinatorTable, // 是否修复协调器表
      boolean repairReplicationTable) // 是否修复复制表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    // Parse the schema
    List<TableSchema> tableSchemaList = getTableSchemaList(schema, options); // 解析模式获取表结构列表

    // Repair tables
    try (SchemaOperator operator = getSchemaOperator(config)) { // 使用try-with-resources获取SchemaOperator
      operator.repairNamespaces(tableSchemaList); // 调用SchemaOperator修复命名空间
      operator.repairTables(tableSchemaList); // 调用SchemaOperator修复表
      if (repairCoordinatorTable) { // 如果需要修复协调器表
        operator.repairCoordinatorTables(options); // 调用SchemaOperator修复协调器表
      }
      if (repairReplicationTable) { // 如果需要修复复制表
        operator.repairReplicationTables(options); // 调用SchemaOperator修复复制表
      }
    } // SchemaOperator自动关闭
  }

  /**
   * Creates tables defined in the schema file. See {@link #load(Properties, Path, Map, boolean,
   * boolean)} for details.
   *
   * @param configProperties ScalarDB config properties.
   * @param schemaFilePath path to schema file.
   * @param options specific options for creating tables.
   * @param createCoordinatorTables create coordinator tables or not.
   * @throws SchemaLoaderException thrown when creating tables fails.
   */
  public static void load( // load方法的简化重载版本，默认不创建复制表
      Properties configProperties, // ScalarDB配置属性对象
      @Nullable Path schemaFilePath, // 模式文件路径
      Map<String, String> options, // 创建表的特定选项
      boolean createCoordinatorTables) // 是否创建协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    load(configProperties, schemaFilePath, options, createCoordinatorTables, false); // 调用完整load方法，createReplicationTables设为false
  }

  /**
   * Creates tables defined in the schema file. See {@link #load(Path, Path, Map, boolean, boolean)}
   * for details.
   *
   * @param configFilePath path to ScalarDB config file.
   * @param schemaFilePath path to schema file.
   * @param options specific options for creating tables.
   * @param createCoordinatorTables create coordinator tables or not.
   * @throws SchemaLoaderException thrown when creating tables fails.
   */
  public static void load( // load方法的简化重载版本，使用配置文件路径，默认不创建复制表
      Path configFilePath, // ScalarDB配置文件路径
      @Nullable Path schemaFilePath, // 模式文件路径
      Map<String, String> options, // 创建表的特定选项
      boolean createCoordinatorTables) // 是否创建协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    load(configFilePath, schemaFilePath, options, createCoordinatorTables, false); // 调用完整load方法，createReplicationTables设为false
  }

  /**
   * Creates tables defined in the schema. See {@link #load(Properties, String, Map, boolean,
   * boolean)} for details.
   *
   * @param configProperties ScalarDB config properties.
   * @param serializedSchemaJson serialized json string schema.
   * @param options specific options for creating tables.
   * @param createCoordinatorTables create coordinator tables or not.
   * @throws SchemaLoaderException thrown when creating tables fails.
   */
  public static void load( // load方法的简化重载版本，使用JSON字符串模式，默认不创建复制表
      Properties configProperties, // ScalarDB配置属性对象
      @Nullable String serializedSchemaJson, // 序列化的JSON字符串模式
      Map<String, String> options, // 创建表的特定选项
      boolean createCoordinatorTables) // 是否创建协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    load(configProperties, serializedSchemaJson, options, createCoordinatorTables, false); // 调用完整load方法，createReplicationTables设为false
  }

  /**
   * Creates tables defined in the schema. See {@link #load(Path, String, Map, boolean, boolean)}
   * for details.
   *
   * @param configFilePath path to ScalarDB config file.
   * @param serializedSchemaJson serialized json string schema.
   * @param options specific options for creating tables.
   * @param createCoordinatorTables create coordinator tables or not.
   * @throws SchemaLoaderException thrown when creating tables fails.
   */
  public static void load( // load方法的简化重载版本，使用配置文件路径和JSON字符串模式，默认不创建复制表
      Path configFilePath, // ScalarDB配置文件路径
      @Nullable String serializedSchemaJson, // 序列化的JSON字符串模式
      Map<String, String> options, // 创建表的特定选项
      boolean createCoordinatorTables) // 是否创建协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    load(configFilePath, serializedSchemaJson, options, createCoordinatorTables, false); // 调用完整load方法，createReplicationTables设为false
  }

  /**
   * Delete tables defined in the schema file. See {@link #unload(Properties, Path, boolean,
   * boolean)} for details.
   *
   * @param configProperties ScalarDB config properties.
   * @param schemaFilePath path to schema file.
   * @param deleteCoordinatorTables delete coordinator tables or not.
   * @throws SchemaLoaderException thrown when deleting tables fails.
   */
  public static void unload( // unload方法的简化重载版本，默认不删除复制表
      Properties configProperties, @Nullable Path schemaFilePath, boolean deleteCoordinatorTables) // 参数：配置属性、模式文件路径、是否删除协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    unload(configProperties, schemaFilePath, deleteCoordinatorTables, false); // 调用完整unload方法，deleteReplicationTables设为false
  }

  /**
   * Delete tables defined in the schema file. See {@link #unload(Path, Path, boolean, boolean)} for
   * details.
   *
   * @param configFilePath path to ScalarDB config file.
   * @param schemaFilePath path to schema file.
   * @param deleteCoordinatorTables delete coordinator tables or not.
   * @throws SchemaLoaderException thrown when deleting tables fails.
   */
  public static void unload( // unload方法的简化重载版本，使用配置文件路径，默认不删除复制表
      Path configFilePath, @Nullable Path schemaFilePath, boolean deleteCoordinatorTables) // 参数：配置文件路径、模式文件路径、是否删除协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    unload(configFilePath, schemaFilePath, deleteCoordinatorTables, false); // 调用完整unload方法，deleteReplicationTables设为false
  }

  /**
   * Delete tables defined in the schema. See {@link #unload(Properties, String, boolean, boolean)}
   * for details.
   *
   * @param configProperties ScalarDB config properties.
   * @param serializedSchemaJson serialized json string schema.
   * @param deleteCoordinatorTables delete coordinator tables or not.
   * @throws SchemaLoaderException thrown when deleting tables fails.
   */
  public static void unload( // unload方法的简化重载版本，使用JSON字符串模式，默认不删除复制表
      Properties configProperties, // ScalarDB配置属性对象
      @Nullable String serializedSchemaJson, // 序列化的JSON字符串模式
      boolean deleteCoordinatorTables) // 是否删除协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    unload(configProperties, serializedSchemaJson, deleteCoordinatorTables, false); // 调用完整unload方法，deleteReplicationTables设为false
  }

  /**
   * Delete tables defined in the schema. See {@link #unload(Path, String, boolean, boolean)} for
   * details.
   *
   * @param configFilePath path to ScalarDB config file.
   * @param serializedSchemaJson serialized json string schema.
   * @param deleteCoordinatorTables delete coordinator tables or not.
   * @throws SchemaLoaderException thrown when deleting tables fails.
   */
  public static void unload( // unload方法的简化重载版本，使用配置文件路径和JSON字符串模式，默认不删除复制表
      Path configFilePath, @Nullable String serializedSchemaJson, boolean deleteCoordinatorTables) // 参数：配置文件路径、JSON字符串模式、是否删除协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    unload(configFilePath, serializedSchemaJson, deleteCoordinatorTables, false); // 调用完整unload方法，deleteReplicationTables设为false
  }

  /**
   * Repair namespaces and tables. See {@link #repairAll(Properties, String, Map, boolean, boolean)}
   * for details.
   *
   * @param configProperties ScalarDB config properties
   * @param serializedSchemaJson serialized json string schema.
   * @param options specific options for repairing.
   * @param repairCoordinatorTable repair coordinator tables or not.
   * @throws SchemaLoaderException thrown when repairing fails.
   */
  public static void repairAll( // repairAll方法的简化重载版本，默认不修复复制表
      Properties configProperties, // ScalarDB配置属性对象
      String serializedSchemaJson, // 序列化的JSON字符串模式
      Map<String, String> options, // 修复的特定选项
      boolean repairCoordinatorTable) // 是否修复协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    repairAll(configProperties, serializedSchemaJson, options, repairCoordinatorTable, false); // 调用完整repairAll方法，repairReplicationTable设为false
  }

  /**
   * Repair namespaces and tables. See {@link #repairAll(Path, String, Map, boolean, boolean)} for
   * details.
   *
   * @param configProperties ScalarDB properties.
   * @param schemaPath path to the schema file.
   * @param options specific options for repairing.
   * @param repairCoordinatorTable repair coordinator tables or not.
   * @throws SchemaLoaderException thrown when repairing fails.
   */
  public static void repairAll( // repairAll方法的简化重载版本，使用Properties配置和模式文件路径，默认不修复复制表
      Properties configProperties, // ScalarDB配置属性对象
      Path schemaPath, // 模式文件路径
      Map<String, String> options, // 修复的特定选项
      boolean repairCoordinatorTable) // 是否修复协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    repairAll(configProperties, schemaPath, options, repairCoordinatorTable, false); // 调用完整repairAll方法，repairReplicationTable设为false
  }

  /**
   * Repair namespaces and tables. See {@link #repairAll(Path, String, Map, boolean, boolean)} for
   * details.
   *
   * @param configPath path to the ScalarDB config.
   * @param serializedSchemaJson serialized json string schema.
   * @param options specific options for repairing.
   * @param repairCoordinatorTable repair coordinator tables or not.
   * @throws SchemaLoaderException thrown when repairing fails.
   */
  public static void repairAll( // repairAll方法的简化重载版本，使用配置文件路径和JSON字符串模式，默认不修复复制表
      Path configPath, // ScalarDB配置文件路径
      String serializedSchemaJson, // 序列化的JSON字符串模式
      Map<String, String> options, // 修复的特定选项
      boolean repairCoordinatorTable) // 是否修复协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    repairAll(configPath, serializedSchemaJson, options, repairCoordinatorTable, false); // 调用完整repairAll方法，repairReplicationTable设为false
  }

  /**
   * Repair namespaces and tables. See {@link #repairAll(Path, Path, Map, boolean, boolean)} for
   * details.
   *
   * @param configPath path to the ScalarDB config.
   * @param schemaPath path to the schema file.
   * @param options specific options for repairing.
   * @param repairCoordinatorTable repair coordinator tables or not.
   * @throws SchemaLoaderException thrown when repairing fails.
   */
  public static void repairAll( // repairAll方法的简化重载版本，使用配置文件路径和模式文件路径，默认不修复复制表
      Path configPath, Path schemaPath, Map<String, String> options, boolean repairCoordinatorTable) // 参数：配置文件路径、模式文件路径、修复选项、是否修复协调器表
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    repairAll(configPath, schemaPath, options, repairCoordinatorTable, false); // 调用完整repairAll方法，repairReplicationTable设为false
  }

  /**
   * Alter the tables defined in the schema. Supported alter operations are:
   *
   * <ul>
   *   <li>add non primary-key columns
   *   <li>create secondary indexes
   *   <li>delete secondary indexes
   * </ul>
   *
   * By comparing the differences between the provided schema and the current schema, it will know
   * which columns should be added and which secondary indexes should be created or deleted. Only
   * the tables with differences will be altered.
   *
   * @param configProperties ScalarDB config properties
   * @param serializedSchemaJson serialized json string schema.
   * @param indexCreationOptions specific options for index creation.
   * @throws SchemaLoaderException thrown when altering tables fails.
   */
  public static void alterTables( // alterTables方法的重载版本，使用Properties配置和JSON字符串模式，修改表结构
      Properties configProperties, // ScalarDB配置属性对象
      String serializedSchemaJson, // 序列化的JSON字符串模式
      Map<String, String> indexCreationOptions) // 索引创建的特定选项
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Right<>(configProperties); // 使用Either的Right分支包装Properties配置
    Either<Path, String> schema = new Right<>(serializedSchemaJson); // 使用Either的Right分支包装JSON字符串模式
    alterTables(config, schema, indexCreationOptions); // 调用内部alterTables方法
  }

  /**
   * Alter the tables defined in the schema. Supported alter operations are:
   *
   * <ul>
   *   <li>add non primary-key columns
   *   <li>create secondary indexes
   *   <li>delete secondary indexes
   * </ul>
   *
   * By comparing the differences between the provided schema and the current schema, it will know
   * which columns should be added and which secondary indexes should be created or deleted. Only
   * the tables with differences will be altered.
   *
   * @param configProperties ScalarDB properties.
   * @param schemaPath path to the schema file.
   * @param indexCreationOptions specific options for index creation.
   * @throws SchemaLoaderException thrown when altering tables fails.
   */
  public static void alterTables( // alterTables方法的重载版本，使用Properties配置和模式文件路径
      Properties configProperties, Path schemaPath, Map<String, String> indexCreationOptions) // 参数：配置属性、模式文件路径、索引创建选项
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Right<>(configProperties); // 使用Either的Right分支包装Properties配置
    Either<Path, String> schema = new Left<>(schemaPath); // 使用Either的Left分支包装模式文件路径
    alterTables(config, schema, indexCreationOptions); // 调用内部alterTables方法
  }

  /**
   * Alter the tables defined in the schema. Supported alter operations are:
   *
   * <ul>
   *   <li>add non primary-key columns
   *   <li>create secondary indexes
   *   <li>delete secondary indexes
   * </ul>
   *
   * By comparing the differences between the provided schema and the current schema, it will know
   * which columns should be added and which secondary indexes should be created or deleted. Only
   * the tables with differences will be altered.
   *
   * @param configPath path to the ScalarDB config.
   * @param serializedSchemaJson serialized json string schema.
   * @param indexCreationOptions specific options for index creation.
   * @throws SchemaLoaderException thrown when altering tables fails.
   */
  public static void alterTables( // alterTables方法的重载版本，使用配置文件路径和JSON字符串模式
      Path configPath, String serializedSchemaJson, Map<String, String> indexCreationOptions) // 参数：配置文件路径、JSON字符串模式、索引创建选项
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Left<>(configPath); // 使用Either的Left分支包装配置文件路径
    Either<Path, String> schema = new Right<>(serializedSchemaJson); // 使用Either的Right分支包装JSON字符串模式
    alterTables(config, schema, indexCreationOptions); // 调用内部alterTables方法
  }

  /**
   * Alter the tables defined in the schema. Supported alter operations are:
   *
   * <ul>
   *   <li>add non primary-key columns
   *   <li>create secondary indexes
   *   <li>delete secondary indexes
   * </ul>
   *
   * By comparing the differences between the provided schema and the current schema, it will know
   * which columns should be added and which secondary indexes should be created or deleted. Only
   * the tables with differences will be altered.
   *
   * @param configPath path to the ScalarDB config.
   * @param schemaPath path to the schema file.
   * @param indexCreationOptions specific options for index creation.
   * @throws SchemaLoaderException thrown when altering tables fails.
   */
  public static void alterTables( // alterTables方法的重载版本，使用配置文件路径和模式文件路径
      Path configPath, Path schemaPath, Map<String, String> indexCreationOptions) // 参数：配置文件路径、模式文件路径、索引创建选项
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Left<>(configPath); // 使用Either的Left分支包装配置文件路径
    Either<Path, String> schema = new Left<>(schemaPath); // 使用Either的Left分支包装模式文件路径
    alterTables(config, schema, indexCreationOptions); // 调用内部alterTables方法
  }

  private static void alterTables( // 内部alterTables方法，实际执行表修改操作的核心实现
      Either<Path, Properties> config, // 使用Either类型包装的配置
      Either<Path, String> schema, // 使用Either类型包装的模式
      Map<String, String> indexCreationOptions) // 索引创建的特定选项
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    // Parse the schema
    List<TableSchema> tableSchemaList = getTableSchemaList(schema, indexCreationOptions); // 解析模式获取表结构列表

    // Alter tables
    try (SchemaOperator operator = getSchemaOperator(config)) { // 使用try-with-resources获取SchemaOperator
      operator.alterTables(tableSchemaList, indexCreationOptions); // 调用SchemaOperator修改表结构
    } // SchemaOperator自动关闭
  }

  /**
   * Import tables defined in the schema.
   *
   * @param configProperties ScalarDB config properties
   * @param serializedSchemaJson serialized json string schema.
   * @param options specific options for importing.
   * @throws SchemaLoaderException thrown when importing tables fails.
   */
  public static void importTables( // importTables方法的重载版本，使用Properties配置和JSON字符串模式，导入表
      Properties configProperties, String serializedSchemaJson, Map<String, String> options) // 参数：配置属性、JSON字符串模式、导入选项
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Right<>(configProperties); // 使用Either的Right分支包装Properties配置
    Either<Path, String> schema = new Right<>(serializedSchemaJson); // 使用Either的Right分支包装JSON字符串模式
    importTables(config, schema, options); // 调用内部importTables方法
  }

  /**
   * Import tables defined in the schema file.
   *
   * @param configProperties ScalarDB properties.
   * @param schemaPath path to the schema file.
   * @param options specific options for importing.
   * @throws SchemaLoaderException thrown when importing tables fails.
   */
  public static void importTables( // importTables方法的重载版本，使用Properties配置和模式文件路径
      Properties configProperties, Path schemaPath, Map<String, String> options) // 参数：配置属性、模式文件路径、导入选项
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Right<>(configProperties); // 使用Either的Right分支包装Properties配置
    Either<Path, String> schema = new Left<>(schemaPath); // 使用Either的Left分支包装模式文件路径
    importTables(config, schema, options); // 调用内部importTables方法
  }

  /**
   * Import tables defined in the schema.
   *
   * @param configPath path to the ScalarDB config.
   * @param serializedSchemaJson serialized json string schema.
   * @param options specific options for importing.
   * @throws SchemaLoaderException thrown when importing tables fails.
   */
  public static void importTables( // importTables方法的重载版本，使用配置文件路径和JSON字符串模式
      Path configPath, String serializedSchemaJson, Map<String, String> options) // 参数：配置文件路径、JSON字符串模式、导入选项
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Left<>(configPath); // 使用Either的Left分支包装配置文件路径
    Either<Path, String> schema = new Right<>(serializedSchemaJson); // 使用Either的Right分支包装JSON字符串模式
    importTables(config, schema, options); // 调用内部importTables方法
  }

  /**
   * Import tables defined in the schema file.
   *
   * @param configPath path to the ScalarDB config.
   * @param schemaPath path to the schema file.
   * @param options specific options for importing.
   * @throws SchemaLoaderException thrown when importing tables fails.
   */
  public static void importTables(Path configPath, Path schemaPath, Map<String, String> options) // 参数：配置文件路径、模式文件路径、导入选项
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Left<>(configPath); // 使用Either的Left分支包装配置文件路径
    Either<Path, String> schema = new Left<>(schemaPath); // 使用Either的Left分支包装模式文件路径
    importTables(config, schema, options); // 调用内部importTables方法
  }

  private static void importTables( // 内部importTables方法，实际执行表导入操作的核心实现
      Either<Path, Properties> config, Either<Path, String> schema, Map<String, String> options) // 参数：配置Either、模式Either、导入选项
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    // Parse the schema
    List<ImportTableSchema> tableSchemaList = getImportTableSchemaList(schema, options); // 解析模式获取导入表结构列表

    // Import tables
    try (SchemaOperator operator = getSchemaOperator(config)) { // 使用try-with-resources获取SchemaOperator
      operator.importTables(tableSchemaList); // 调用SchemaOperator导入表
    } // SchemaOperator自动关闭
  }

  /**
   * Upgrades the ScalarDB environment to support the latest version of the ScalarDB API. Typically,
   * as indicated in the release notes, you will need to run this method after updating the ScalarDB
   * version that your application environment uses.
   *
   * @param configPath path to the ScalarDB config properties.
   * @param options specific options for upgrading.
   * @throws SchemaLoaderException thrown when upgrading failed.
   */
  public static void upgrade(Path configPath, Map<String, String> options) // upgrade方法的重载版本，使用配置文件路径，升级ScalarDB环境以支持最新API版本
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Left<>(configPath); // 使用Either的Left分支包装配置文件路径
    upgrade(config, options); // 调用内部upgrade方法
  }

  /**
   * Upgrades the ScalarDB environment to support the latest version of the ScalarDB API. Typically,
   * as indicated in the release notes, you will need to run this method after updating the ScalarDB
   * version that your application environment uses.
   *
   * @param configProperties ScalarDB config properties.
   * @param options specific options for upgrading.
   * @throws SchemaLoaderException thrown when upgrading failed.
   */
  public static void upgrade(Properties configProperties, Map<String, String> options) // upgrade方法的重载版本，使用Properties配置
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    Either<Path, Properties> config = new Right<>(configProperties); // 使用Either的Right分支包装Properties配置
    upgrade(config, options); // 调用内部upgrade方法
  }

  private static void upgrade(Either<Path, Properties> config, Map<String, String> options) // 内部upgrade方法，实际执行升级操作的核心实现
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    getSchemaOperator(config).upgrade(options); // 获取SchemaOperator并调用upgrade方法执行升级
  }

  @VisibleForTesting
  static SchemaOperator getSchemaOperator(Either<Path, Properties> config) // 根据配置获取SchemaOperator对象，用于测试可见性
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    if (config.isLeft()) { // 如果Either是Left分支（表示是文件路径）
      assert config.getLeft() != null; // 断言Left值不为null
      try { // 尝试创建SchemaOperator
        return new SchemaOperator(config.getLeft()); // 使用配置文件路径创建SchemaOperator
      } catch (IOException e) { // 捕获IO异常
        throw new SchemaLoaderException( // 抛出SchemaLoaderException
            SchemaLoaderError.READING_CONFIG_FILE_FAILED.buildMessage( // 构建错误消息
                config.getLeft().toAbsolutePath()), // 使用配置文件的绝对路径
            e); // 传递原始异常
      }
    } else { // 如果Either是Right分支（表示是Properties对象）
      assert config.getRight() != null; // 断言Right值不为null
      return new SchemaOperator(config.getRight()); // 使用Properties对象创建SchemaOperator
    }
  }

  private static List<TableSchema> getTableSchemaList( // 解析模式并返回表结构列表
      Either<Path, String> schema, Map<String, String> options) throws SchemaLoaderException { // 参数：模式Either、选项Map
    if ((schema.isLeft() && schema.getLeft() != null) // 如果Either是Left分支且值不为null（模式文件路径）
        || (schema.isRight() && schema.getRight() != null)) { // 或者Either是Right分支且值不为null（JSON字符串）
      try { // 尝试解析模式
        SchemaParser schemaParser = getSchemaParser(schema, options); // 获取SchemaParser对象
        return schemaParser.parse(); // 调用parse方法解析模式并返回表结构列表
      } catch (IllegalArgumentException | IllegalStateException | JsonParseException e) { // 捕获解析异常
        throw new SchemaLoaderException( // 抛出SchemaLoaderException
            SchemaLoaderError.PARSING_SCHEMA_JSON_FAILED.buildMessage(e.getMessage()), e); // 构建错误消息并传递原始异常
      }
    }
    return Collections.emptyList(); // 如果模式为空，返回空列表
  }

  @VisibleForTesting
  static SchemaParser getSchemaParser(Either<Path, String> schema, Map<String, String> options) // 根据模式和选项获取SchemaParser对象，用于测试可见性
      throws SchemaLoaderException { // 抛出SchemaLoaderException
    assert (schema.isLeft() && schema.getLeft() != null) // 断言Either是Left分支且值不为null
        || (schema.isRight() && schema.getRight() != null); // 或者Either是Right分支且值不为null
    if (schema.isLeft()) { // 如果Either是Left分支（模式文件路径）
      assert schema.getLeft() != null; // 断言Left值不为null
      try { // 尝试创建SchemaParser
        return new SchemaParser(schema.getLeft(), options); // 使用模式文件路径创建SchemaParser
      } catch (IOException e) { // 捕获IO异常
        throw new SchemaLoaderException( // 抛出SchemaLoaderException
            SchemaLoaderError.READING_SCHEMA_FILE_FAILED.buildMessage( // 构建错误消息
                schema.getLeft().toAbsolutePath()), // 使用模式文件的绝对路径
            e); // 传递原始异常
      }
    } else { // 如果Either是Right分支（JSON字符串）
      return new SchemaParser(schema.getRight(), options); // 使用JSON字符串创建SchemaParser
    }
  }

  private static List<ImportTableSchema> getImportTableSchemaList( // 解析导入模式并返回导入表结构列表
      Either<Path, String> schema, Map<String, String> options) throws SchemaLoaderException { // 参数：模式Either、选项Map
    if ((schema.isLeft() && schema.getLeft() != null) // 如果Either是Left分支且值不为null
        || (schema.isRight() && schema.getRight() != null)) { // 或者Either是Right分支且值不为null
      try { // 尝试解析导入模式
        ImportSchemaParser schemaParser = getImportSchemaParser(schema, options); // 获取ImportSchemaParser对象
        return schemaParser.parse(); // 调用parse方法解析模式并返回导入表结构列表
      } catch (IllegalArgumentException | IllegalStateException | JsonParseException e) { // 捕获解析异常
        throw new SchemaLoaderException( // 抛出SchemaLoaderException
            SchemaLoaderError.PARSING_SCHEMA_JSON_FAILED.buildMessage(e.getMessage()), e); // 构建错误消息并传递原始异常
      }
    }
    return Collections.emptyList(); // 如果模式为空，返回空列表
  }

  @VisibleForTesting
  static ImportSchemaParser getImportSchemaParser( // 根据模式和选项获取ImportSchemaParser对象，用于测试可见性
      Either<Path, String> schema, Map<String, String> options) throws SchemaLoaderException { // 参数：模式Either、选项Map
    assert (schema.isLeft() && schema.getLeft() != null) // 断言Either是Left分支且值不为null
        || (schema.isRight() && schema.getRight() != null); // 或者Either是Right分支且值不为null
    if (schema.isLeft()) { // 如果Either是Left分支（模式文件路径）
      assert schema.getLeft() != null; // 断言Left值不为null
      try { // 尝试创建ImportSchemaParser
        return new ImportSchemaParser(schema.getLeft(), options); // 使用模式文件路径创建ImportSchemaParser
      } catch (IOException e) { // 捕获IO异常
        throw new SchemaLoaderException( // 抛出SchemaLoaderException
            SchemaLoaderError.READING_SCHEMA_FILE_FAILED.buildMessage( // 构建错误消息
                schema.getLeft().toAbsolutePath()), // 使用模式文件的绝对路径
            e); // 传递原始异常
      }
    } else { // 如果Either是Right分支（JSON字符串）
      return new ImportSchemaParser(schema.getRight(), options); // 使用JSON字符串创建ImportSchemaParser
    }
  }
}
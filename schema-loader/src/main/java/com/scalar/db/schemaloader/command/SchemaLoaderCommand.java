package com.scalar.db.schemaloader.command; // SchemaLoader命令行工具的命令包，包含各种存储后端的命令实现

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map构建器，用于构建配置选项映射
import com.scalar.db.schemaloader.SchemaLoader; // 导入SchemaLoader核心类，负责执行schema的加载、删除、修复等操作
import com.scalar.db.schemaloader.SchemaLoaderError; // 导入SchemaLoader错误枚举，定义各种错误消息模板
import com.scalar.db.schemaloader.SchemaLoaderException; // 导入SchemaLoader异常类，用于抛出schema操作相关的异常
import com.scalar.db.storage.cassandra.CassandraAdmin; // 导入Cassandra管理类，提供Cassandra特定的配置常量
import com.scalar.db.storage.cassandra.CassandraAdmin.CompactionStrategy; // 导入Cassandra压缩策略枚举，支持LCS、STCS、TWCS
import com.scalar.db.storage.cassandra.CassandraAdmin.ReplicationStrategy; // 导入Cassandra复制策略枚举，支持SimpleStrategy和NetworkTopologyStrategy
import com.scalar.db.storage.dynamo.DynamoAdmin; // 导入DynamoDB管理类，提供DynamoDB特定的配置常量
import java.nio.file.Path; // 导入Java NIO的Path类，用于表示文件系统路径
import java.util.Map; // 导入Java Map接口，用于存储配置选项的键值对
import java.util.concurrent.Callable; // 导入Callable接口，使类可以作为命令行任务被调用
import org.slf4j.Logger; // 导入SLF4J日志接口，用于记录日志信息
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂，用于创建Logger实例
import picocli.CommandLine.ArgGroup; // 导入PicoCLI的参数组注解，用于将相关参数分组
import picocli.CommandLine.Command; // 导入PicoCLI的命令注解，用于标记命令行主命令
import picocli.CommandLine.Option; // 导入PicoCLI的选项注解，用于定义命令行参数选项

@Command( // 使用PicoCLI的Command注解定义命令行命令
    name = "scalardb-schema-loader", // 命令名称，用于在命令行中调用该工具
    description = "Create/Delete schemas in the storage defined in the config file") // 命令描述，说明该工具的主要功能是在配置文件定义的存储中创建或删除schema
public class SchemaLoaderCommand implements Callable<Integer> { // SchemaLoader命令类，实现Callable接口以支持命令行调用，返回整数表示执行结果
  private static final Logger logger = LoggerFactory.getLogger(SchemaLoaderCommand.class); // 创建SLF4J日志记录器，用于记录命令执行过程中的信息和错误

  @Option( // 使用PicoCLI的Option注解定义命令行选项参数
      names = "--replication-strategy", // 参数名称为--replication-strategy，用于指定Cassandra的复制策略
      description = // 参数描述，说明该选项的作用和限制
          "The replication strategy, must be SimpleStrategy or NetworkTopologyStrategy (supported in Cassandra)") // 描述内容：复制策略必须是SimpleStrategy或NetworkTopologyStrategy（仅Cassandra支持）
  private ReplicationStrategy replicationStrategy; // Cassandra复制策略成员变量，存储用户指定的复制策略，用于控制数据在集群中的复制方式

  @Option( // 使用PicoCLI的Option注解定义命令行选项参数
      names = "--compaction-strategy", // 参数名称为--compaction-strategy，用于指定Cassandra的压缩策略
      description = "The compaction strategy, must be LCS, STCS or TWCS (supported in Cassandra)") // 参数描述：压缩策略必须是LCS、STCS或TWCS（仅Cassandra支持）
  private CompactionStrategy compactionStrategy; // Cassandra压缩策略成员变量，存储用户指定的压缩策略，用于控制SSTable的合并和压缩方式

  @Option( // 使用PicoCLI的Option注解定义命令行选项参数
      names = "--replication-factor", // 参数名称为--replication-factor，用于指定Cassandra的复制因子
      description = "The replication factor (supported in Cassandra)") // 参数描述：复制因子（仅Cassandra支持），决定每个数据分区的副本数量
  private String replicationFactor; // Cassandra复制因子成员变量，存储用户指定的复制因子值，以字符串形式存储

  @Option(names = "--ru", description = "Base resource unit (supported in DynamoDB, Cosmos DB)") // 使用PicoCLI的Option注解定义--ru参数，描述为基础资源单位（DynamoDB和Cosmos DB支持）
  private String ru; // 资源单位成员变量，存储用户指定的RU值，用于DynamoDB和Cosmos DB的容量配置

  @Option( // 使用PicoCLI的Option注解定义命令行选项参数
      names = "--no-scaling", // 参数名称为--no-scaling，用于禁用自动扩缩容
      description = "Disable auto-scaling (supported in DynamoDB, Cosmos DB)") // 参数描述：禁用自动扩缩容（DynamoDB和Cosmos DB支持）
  private Boolean noScaling; // 禁用自动扩缩容标志成员变量，存储用户是否选择禁用自动扩缩容

  @Option(names = "--no-backup", description = "Disable continuous backup (supported in DynamoDB)") // 使用PicoCLI的Option注解定义--no-backup参数，描述为禁用连续备份（仅DynamoDB支持）
  private Boolean noBackup; // 禁用连续备份标志成员变量，存储用户是否选择禁用DynamoDB的连续备份功能

  @Option( // 使用PicoCLI的Option注解定义命令行选项参数
      names = {"-c", "--config"}, // 参数名称支持-c和--config两种形式，用于指定ScalarDB配置文件路径
      description = "Path to the config file of ScalarDB", // 参数描述：ScalarDB配置文件的路径
      required = true) // 标记该参数为必填项，用户必须提供配置文件路径
  private Path configPath; // 配置文件路径成员变量，存储ScalarDB配置文件的完整路径

  @Option( // 使用PicoCLI的Option注解定义命令行选项参数
      names = "--coordinator", // 参数名称为--coordinator，用于指定是否操作协调器表
      description = "Create/delete/repair coordinator tables", // 参数描述：创建/删除/修复协调器表
      defaultValue = "false") // 参数默认值为false，表示默认不操作协调器表
  private boolean coordinator; // 协调器表操作标志成员变量，控制是否对协调器表进行创建、删除或修复操作

  @Option( // 使用PicoCLI的Option注解定义命令行选项参数
      names = "--replication-tables", // 参数名称为--replication-tables，用于指定是否操作复制表
      description = "Create/delete/repair replication tables", // 参数描述：创建/删除/修复复制表
      defaultValue = "false") // 参数默认值为false，表示默认不操作复制表
  private boolean replicationTables; // 复制表操作标志成员变量，控制是否对复制表进行创建、删除或修复操作

  @Option( // 使用PicoCLI的Option注解定义命令行选项参数
      names = {"-f", "--schema-file"}, // 参数名称支持-f和--schema-file两种形式，用于指定schema JSON文件路径
      description = "Path to the schema json file") // 参数描述：schema JSON文件的路径
  private Path schemaFile; // Schema文件路径成员变量，存储包含表结构定义的JSON文件路径

  @ArgGroup private Mode mode; // 使用PicoCLI的ArgGroup注解将Mode类作为参数组，用于互斥的操作模式选择

  private static class Mode { // 内部静态Mode类，用于定义互斥的操作模式参数组，确保用户只能选择一种操作模式

    @Option( // 使用PicoCLI的Option注解定义命令行选项参数
        names = {"-D", "--delete-all"}, // 参数名称支持-D和--delete-all两种形式，用于删除所有表
        description = "Delete tables", // 参数描述：删除表
        defaultValue = "false") // 参数默认值为false，表示默认不执行删除操作
    boolean deleteTables; // 删除表标志成员变量，设置为true时将执行删除所有表的操作

    @Option( // 使用PicoCLI的Option注解定义命令行选项参数
        names = {"--repair-all"}, // 参数名称为--repair-all，用于修复处于未知状态的命名空间和表
        description = // 参数描述，详细说明repair-all操作的功能
            "Repair namespaces and tables that are in an unknown state: it re-creates namespaces, tables, secondary indexes, and their metadata if necessary.", // 描述内容：修复处于未知状态的命名空间和表：必要时重新创建命名空间、表、二级索引及其元数据
        defaultValue = "false") // 参数默认值为false，表示默认不执行修复操作
    boolean repairAll; // 修复所有标志成员变量，设置为true时将执行修复所有命名空间和表的操作

    @Option( // 使用PicoCLI的Option注解定义命令行选项参数
        names = {"-A", "--alter"}, // 参数名称支持-A和--alter两种形式，用于修改现有表结构
        description = // 参数描述，详细说明alter操作的功能
            "Alter tables : it will add new columns and create/delete secondary index for existing tables. " // 描述内容：修改表：将为现有表添加新列并创建/删除二级索引
                + "It compares the provided table schema to the existing schema to decide which columns need to be added and which indexes need to be created or deleted", // 描述续：它将提供的表模式与现有模式进行比较，以决定需要添加哪些列以及需要创建或删除哪些索引
        defaultValue = "false") // 参数默认值为false，表示默认不执行修改操作
    boolean alterTables; // 修改表标志成员变量，设置为true时将执行修改表结构的操作

    @Option( // 使用PicoCLI的Option注解定义命令行选项参数
        names = {"-I", "--import"}, // 参数名称支持-I和--import两种形式，用于导入现有表到ScalarDB
        description = "Import tables : it will import existing non-ScalarDB tables to ScalarDB.", // 参数描述：导入表：将现有的非ScalarDB表导入到ScalarDB中
        defaultValue = "false") // 参数默认值为false，表示默认不执行导入操作
    boolean importTables; // 导入表标志成员变量，设置为true时将执行导入现有表到ScalarDB的操作

    @Option( // 使用PicoCLI的Option注解定义命令行选项参数
        names = {"--upgrade"}, // 参数名称为--upgrade，用于升级ScalarDB环境以支持最新版本的API
        description = // 参数描述，详细说明upgrade操作的功能和使用场景
            "Upgrades the ScalarDB environment to support the latest version of the ScalarDB API. Typically, as indicated in the release notes, you will need to run this command after" // 描述内容：升级ScalarDB环境以支持最新版本的ScalarDB API。通常，如发行说明中所述，您需要在更新应用环境使用的ScalarDB版本后运行此命令
                + " updating the ScalarDB version that your application environment uses.", // 描述续：更新您的应用环境使用的ScalarDB版本之后
        defaultValue = "false") // 参数默认值为false，表示默认不执行升级操作
    boolean upgrade; // 升级标志成员变量，设置为true时将执行升级ScalarDB环境的操作
  }

  @Override // 重写Callable接口的call方法，实现命令行调用的主逻辑
  public Integer call() throws Exception { // call方法签名，返回Integer类型的执行结果，可能抛出异常
    logger.info("Config path: {}", configPath); // 记录配置文件路径信息到日志，便于调试和问题追踪
    logger.info("Schema path: {}", schemaFile); // 记录schema文件路径信息到日志，便于调试和问题追踪

    if (mode == null) { // 判断用户是否指定了操作模式，如果mode为null表示没有指定任何特殊模式
      createTables(); // 执行创建表操作，这是默认的操作模式
    } else if (mode.deleteTables) { // 如果用户指定了删除表模式
      SchemaLoader.unload(configPath, schemaFile, coordinator, replicationTables); // 调用SchemaLoader的unload方法删除所有表，包括协调器表和复制表（根据标志决定）
    } else if (mode.repairAll) { // 如果用户指定了修复所有模式
      repairAll(); // 调用repairAll方法执行修复操作
    } else if (mode.alterTables) { // 如果用户指定了修改表模式
      alterTables(); // 调用alterTables方法执行表结构修改操作
    } else if (mode.importTables) { // 如果用户指定了导入表模式
      importTables(); // 调用importTables方法执行表导入操作
    } else if (mode.upgrade) { // 如果用户指定了升级模式
      upgrade(); // 调用upgrade方法执行ScalarDB环境升级操作
    }
    return 0; // 返回0表示命令执行成功，非零值通常表示执行失败
  }

  private void createTables() throws SchemaLoaderException { // 创建表方法，负责在存储中创建schema定义的所有表，可能抛出SchemaLoaderException
    Map<String, String> options = prepareAllOptions(); // 调用prepareAllOptions方法准备所有存储后端相关的配置选项
    SchemaLoader.load(configPath, schemaFile, options, coordinator, replicationTables); // 调用SchemaLoader的load方法执行表创建操作，传入配置路径、schema文件、选项以及协调器表和复制表标志
  }

  private void repairAll() throws SchemaLoaderException { // 修复所有方法，负责修复处于未知状态的命名空间和表，可能抛出SchemaLoaderException
    if (schemaFile == null) { // 检查用户是否提供了schema文件路径
      throw new IllegalArgumentException( // 如果未提供schema文件，抛出非法参数异常
          SchemaLoaderError.SPECIFYING_SCHEMA_FILE_REQUIRED_WHEN_USING_REPAIR_ALL.buildMessage()); // 使用SchemaLoaderError构建具体的错误消息，提示用户在使用repair-all时必须指定schema文件
    }
    Map<String, String> options = prepareAllOptions(); // 调用prepareAllOptions方法准备所有存储后端相关的配置选项
    SchemaLoader.repairAll(configPath, schemaFile, options, coordinator, replicationTables); // 调用SchemaLoader的repairAll方法执行修复操作，传入配置路径、schema文件、选项以及协调器表和复制表标志
  }

  private void alterTables() throws SchemaLoaderException { // 修改表方法，负责修改现有表的结构，可能抛出SchemaLoaderException
    if (schemaFile == null) { // 检查用户是否提供了schema文件路径
      throw new IllegalArgumentException( // 如果未提供schema文件，抛出非法参数异常
          SchemaLoaderError.SPECIFYING_SCHEMA_FILE_REQUIRED_WHEN_USING_ALTER.buildMessage()); // 使用SchemaLoaderError构建具体的错误消息，提示用户在使用alter时必须指定schema文件
    }
    Map<String, String> options = prepareOptions(DynamoAdmin.NO_SCALING); // 调用prepareOptions方法准备配置选项，只包含DynamoDB的NO_SCALING选项
    SchemaLoader.alterTables(configPath, schemaFile, options); // 调用SchemaLoader的alterTables方法执行表结构修改操作，传入配置路径、schema文件和选项
  }

  private void importTables() throws SchemaLoaderException { // 导入表方法，负责将现有的非ScalarDB表导入到ScalarDB中，可能抛出SchemaLoaderException
    if (schemaFile == null) { // 检查用户是否提供了schema文件路径
      throw new IllegalArgumentException( // 如果未提供schema文件，抛出非法参数异常
          SchemaLoaderError.SPECIFYING_SCHEMA_FILE_REQUIRED_WHEN_USING_IMPORT.buildMessage()); // 使用SchemaLoaderError构建具体的错误消息，提示用户在使用import时必须指定schema文件
    }

    if (coordinator) { // 检查用户是否指定了coordinator标志
      throw new IllegalArgumentException( // 如果指定了coordinator标志，抛出非法参数异常
          SchemaLoaderError.SPECIFYING_COORDINATOR_WITH_IMPORT_NOT_ALLOWED.buildMessage()); // 使用SchemaLoaderError构建具体的错误消息，提示用户导入操作不支持协调器表
    }
    Map<String, String> options = prepareAllOptions(); // 调用prepareAllOptions方法准备所有存储后端相关的配置选项
    SchemaLoader.importTables(configPath, schemaFile, options); // 调用SchemaLoader的importTables方法执行表导入操作，传入配置路径、schema文件和选项
  }

  private void upgrade() throws SchemaLoaderException { // 升级方法，负责升级ScalarDB环境以支持最新版本的API，可能抛出SchemaLoaderException
    Map<String, String> options = prepareAllOptions(); // 调用prepareAllOptions方法准备所有存储后端相关的配置选项
    SchemaLoader.upgrade(configPath, options); // 调用SchemaLoader的upgrade方法执行升级操作，传入配置路径和选项
  }

  private Map<String, String> prepareAllOptions() { // 准备所有选项方法，收集所有存储后端相关的配置选项并构建为Map
    return prepareOptions( // 调用prepareOptions方法，传入所有支持的配置选项常量
        CassandraAdmin.REPLICATION_STRATEGY, // Cassandra复制策略选项
        CassandraAdmin.COMPACTION_STRATEGY, // Cassandra压缩策略选项
        CassandraAdmin.REPLICATION_FACTOR, // Cassandra复制因子选项
        DynamoAdmin.REQUEST_UNIT, // DynamoDB资源单位选项
        DynamoAdmin.NO_SCALING, // DynamoDB禁用自动扩缩容选项
        DynamoAdmin.NO_BACKUP); // DynamoDB禁用连续备份选项
  }

  private Map<String, String> prepareOptions(String... options) { // 准备选项方法，根据传入的选项常量数组构建配置选项Map
    ImmutableMap.Builder<String, String> optionToValue = ImmutableMap.builder(); // 创建不可变Map的构建器，用于构建最终的配置选项映射
    for (String option : options) { // 遍历传入的选项常量数组
      switch (option) { // 使用switch语句根据选项常量进行分支处理
        case CassandraAdmin.REPLICATION_STRATEGY: // 如果选项是Cassandra复制策略
          if (replicationStrategy != null) { // 检查用户是否设置了复制策略
            optionToValue.put(CassandraAdmin.REPLICATION_STRATEGY, replicationStrategy.toString()); // 如果设置了，将复制策略名称和值添加到Map中
          }
          break; // 跳出当前case
        case CassandraAdmin.COMPACTION_STRATEGY: // 如果选项是Cassandra压缩策略
          if (compactionStrategy != null) { // 检查用户是否设置了压缩策略
            optionToValue.put(CassandraAdmin.COMPACTION_STRATEGY, compactionStrategy.toString()); // 如果设置了，将压缩策略名称和值添加到Map中
          }
          break; // 跳出当前case
        case CassandraAdmin.REPLICATION_FACTOR: // 如果选项是Cassandra复制因子
          if (replicationFactor != null) { // 检查用户是否设置了复制因子
            optionToValue.put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor); // 如果设置了，将复制因子名称和值添加到Map中
          }
          break; // 跳出当前case
        case DynamoAdmin.REQUEST_UNIT: // 如果选项是DynamoDB资源单位
          if (ru != null) { // 检查用户是否设置了资源单位
            optionToValue.put(DynamoAdmin.REQUEST_UNIT, ru); // 如果设置了，将资源单位名称和值添加到Map中
          }
          break; // 跳出当前case
        case DynamoAdmin.NO_SCALING: // 如果选项是DynamoDB禁用自动扩缩容
          if (noScaling != null) { // 检查用户是否设置了禁用自动扩缩容标志
            optionToValue.put(DynamoAdmin.NO_SCALING, noScaling.toString()); // 如果设置了，将禁用自动扩缩容名称和值添加到Map中
          }
          break; // 跳出当前case
        case DynamoAdmin.NO_BACKUP: // 如果选项是DynamoDB禁用连续备份
          if (noBackup != null) { // 检查用户是否设置了禁用连续备份标志
            optionToValue.put(DynamoAdmin.NO_BACKUP, noBackup.toString()); // 如果设置了，将禁用连续备份名称和值添加到Map中
          }
          break; // 跳出当前case
        default: // 如果遇到未知的选项常量
          throw new AssertionError("Unknown option " + option); // 抛出断言错误，表示代码逻辑有问题，出现了未预期的选项
      }
    }
    return optionToValue.build(); // 构建并返回不可变的配置选项Map
  }
} // SchemaLoaderCommand类结束

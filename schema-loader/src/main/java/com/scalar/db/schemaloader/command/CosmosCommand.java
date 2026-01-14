package com.scalar.db.schemaloader.command; // SchemaLoader命令包，包含各种数据库特定的命令实现

import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于管理数据库连接参数
import com.scalar.db.schemaloader.SchemaLoaderException; // 导入SchemaLoader异常类，用于处理模式加载过程中的错误
import com.scalar.db.storage.cosmos.CosmosAdmin; // 导入Cosmos DB管理类，用于执行Cosmos DB特定的管理操作
import com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig; // 导入一致性提交配置类，用于配置事务相关参数
import com.scalar.db.transaction.consensuscommit.Coordinator; // 导入协调器类，用于管理分布式事务的协调工作
import java.util.HashMap; // 导入HashMap类，用于存储键值对映射
import java.util.Map; // 导入Map接口，用于定义映射类型
import java.util.Properties; // 导入Properties类，用于管理配置属性
import java.util.concurrent.Callable; // 导入Callable接口，用于定义可调用的任务
import picocli.CommandLine.ArgGroup; // 导入picocli的参数组注解，用于组织相关的命令行参数
import picocli.CommandLine.Command; // 导入picocli的命令注解，用于标记命令类
import picocli.CommandLine.Option; // 导入picocli的选项注解，用于定义命令行选项

@Command( // 使用picocli的Command注解标记这是一个命令类
    name = "java -jar scalardb-schema-loader-<version>.jar --cosmos", // 命令名称，显示如何运行该命令
    description = "Create/Delete Cosmos DB schemas") // 命令描述，说明该命令用于创建或删除Cosmos DB模式
public class CosmosCommand extends StorageSpecificCommand implements Callable<Integer> { // CosmosCommand类，继承自StorageSpecificCommand并实现Callable接口，用于处理Cosmos DB相关的命令行操作

  @Option( // 使用Option注解定义命令行选项
      names = {"-h", "--host"}, // 选项名称，支持短选项-h和长选项--host
      description = "Cosmos DB account URI", // 选项描述，说明这是Cosmos DB账户的URI
      required = true) // 标记为必填选项
  private String uri; // 私有成员变量，存储Cosmos DB账户的URI地址

  // For backward compatibility // 向后兼容性注释，保留username选项以兼容旧版本
  @SuppressWarnings("UnusedVariable") // 抑制未使用变量的警告，因为username仅用于向后兼容
  @Option( // 使用Option注解定义命令行选项
      names = {"-u", "--user"}, // 选项名称，支持短选项-u和长选项--user
      description = "DB username", // 选项描述，说明这是数据库用户名
      hidden = true) // 隐藏该选项，不在帮助信息中显示
  private String username; // 私有成员变量，存储数据库用户名（已废弃，仅用于向后兼容）

  @Option( // 使用Option注解定义命令行选项
      names = {"-p", "--password"}, // 选项名称，支持短选项-p和长选项--password
      description = "Cosmos DB key", // 选项描述，说明这是Cosmos DB的访问密钥
      required = true) // 标记为必填选项
  private String key; // 私有成员变量，存储Cosmos DB的访问密钥

  @Option( // 使用Option注解定义命令行选项
      names = {"-r", "--ru"}, // 选项名称，支持短选项-r和长选项--ru
      description = "Base resource unit") // 选项描述，说明这是基础资源单位（RU）
  private String ru; // 私有成员变量，存储Cosmos DB的基础资源单位配置

  @Option(names = "--no-scaling", description = "Disable auto-scaling for Cosmos DB") // 使用Option注解定义命令行选项，名称为--no-scaling，描述为禁用Cosmos DB的自动缩放功能
  private Boolean noScaling; // 私有成员变量，存储是否禁用自动缩放的布尔值配置

  // For test // 测试用途注释
  @Option( // 使用Option注解定义命令行选项
      names = {"--table-metadata-database-prefix"}, // 选项名称，指定表元数据数据库前缀
      description = "Table metadata database prefix", // 选项描述，说明这是表元数据数据库的前缀
      hidden = true) // 隐藏该选项，仅在测试时使用
  private String tableMetadataDatabasePrefix; // 私有成员变量，存储表元数据数据库的前缀（用于测试）

  // For test // 测试用途注释
  @Option( // 使用Option注解定义命令行选项
      names = {"--coordinator-namespace-prefix"}, // 选项名称，指定协调器命名空间前缀
      description = "Coordinator namespace prefix", // 选项描述，说明这是协调器命名空间的前缀
      hidden = true) // 隐藏该选项，仅在测试时使用
  private String coordinatorNamespacePrefix; // 私有成员变量，存储协调器命名空间的前缀（用于测试）

  @ArgGroup private CosmosMode cosmosMode; // 使用ArgGroup注解将相关选项分组，cosmosMode对象包含Cosmos DB特定的操作模式

  /**
   * To be able to have a "--repair-all" option description that is different only for the
   * CosmosCommand, a cosmos specific version of {@link Mode} had to be created. Eventually, the
   * only difference with {@link Mode} is the {@link CosmosMode#repairTables} description value
   */ // JavaDoc注释，说明创建CosmosMode类的原因：为了为CosmosCommand提供特定的"--repair-all"选项描述，与通用Mode类的主要区别在于repairTables的描述值
  private static class CosmosMode { // 私有静态内部类CosmosMode，定义Cosmos DB特定的操作模式

    @Option( // 使用Option注解定义命令行选项
        names = {"-D", "--delete-all"}, // 选项名称，支持短选项-D和长选项--delete-all
        description = "Delete tables", // 选项描述，说明该选项用于删除表
        defaultValue = "false") // 默认值为false
    boolean deleteTables; // 布尔成员变量，标记是否执行删除表操作

    @Option( // 使用Option注解定义命令行选项
        names = {"--repair-all"}, // 选项名称，指定为--repair-all
        description = // 选项描述，说明该选项用于修复表：修复现有表的表元数据并修复附加到每个表的存储过程
            "Repair tables : it repairs the table metadata of existing tables and repairs stored procedure attached to each table",
        defaultValue = "false") // 默认值为false
    boolean repairTables; // 布尔成员变量，标记是否执行修复表操作

    @Option( // 使用Option注解定义命令行选项
        names = {"-A", "--alter"}, // 选项名称，支持短选项-A和长选项--alter
        description = // 选项描述，说明该选项用于修改表：为现有表添加新列并创建/删除二级索引，通过比较提供的表模式与现有模式来决定需要添加哪些列以及需要创建或删除哪些索引
            "Alter tables : it will add new columns and create/delete secondary index for existing tables. "
                + "It compares the provided table schema to the existing schema to decide which columns need to be added and which indexes need to be created or deleted",
        defaultValue = "false") // 默认值为false
    boolean alterTables; // 布尔成员变量，标记是否执行修改表操作
  } // CosmosMode内部类结束

  @Override // 重写父类方法
  public Integer call() throws SchemaLoaderException { // 实现Callable接口的call方法，执行Cosmos DB命令的核心逻辑，可能抛出SchemaLoaderException异常
    Properties props = new Properties(); // 创建Properties对象，用于存储数据库连接配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, uri); // 设置Cosmos DB的连接点（URI）到配置属性中
    props.setProperty(DatabaseConfig.PASSWORD, key); // 设置Cosmos DB的访问密钥到配置属性中
    props.setProperty(DatabaseConfig.STORAGE, "cosmos"); // 设置存储类型为cosmos到配置属性中

    // For test // 测试用途注释
    if (tableMetadataDatabasePrefix != null) { // 检查是否设置了表元数据数据库前缀（用于测试）
      props.setProperty( // 设置系统命名空间名称到配置属性中
          DatabaseConfig.SYSTEM_NAMESPACE_NAME, // 配置键为系统命名空间名称
          tableMetadataDatabasePrefix + DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME); // 配置值为前缀加上默认系统命名空间名称
    } // if语句结束
    if (coordinatorNamespacePrefix != null) { // 检查是否设置了协调器命名空间前缀（用于测试）
      props.setProperty( // 设置协调器命名空间到配置属性中
          ConsensusCommitConfig.COORDINATOR_NAMESPACE, // 配置键为协调器命名空间
          coordinatorNamespacePrefix + Coordinator.NAMESPACE); // 配置值为前缀加上协调器默认命名空间
    } // if语句结束

    Map<String, String> options = new HashMap<>(); // 创建HashMap对象，用于存储Cosmos DB特定的配置选项
    if (ru != null) { // 检查是否设置了资源单位（RU）
      options.put(CosmosAdmin.REQUEST_UNIT, ru); // 将资源单位配置添加到选项映射中
    } // if语句结束
    if (noScaling != null) { // 检查是否设置了禁用自动缩放选项
      options.put(CosmosAdmin.NO_SCALING, noScaling.toString()); // 将禁用自动缩放配置添加到选项映射中
    } // if语句结束

    execute(props, options); // 调用父类的execute方法，使用配置属性和选项执行实际的数据库操作
    return 0; // 返回0表示命令执行成功
  } // call方法结束

  @Override // 重写父类方法
  Mode getMode() { // 获取当前的操作模式，将CosmosMode转换为通用的Mode对象
    if (cosmosMode == null) { // 检查cosmosMode是否为空
      return null; // 如果为空则返回null
    } // if语句结束

    Mode mode = new Mode(); // 创建Mode对象，用于存储操作模式信息
    if (cosmosMode.deleteTables) { // 检查是否设置了删除表模式
      mode.deleteTables = true; // 设置Mode对象的deleteTables标志为true
    } else if (cosmosMode.repairTables) { // 否则检查是否设置了修复表模式
      mode.repairTables = true; // 设置Mode对象的repairTables标志为true
    } else if (cosmosMode.alterTables) { // 否则检查是否设置了修改表模式
      mode.alterTables = true; // 设置Mode对象的alterTables标志为true
    } // if-else if语句结束
    return mode; // 返回配置好的Mode对象
  } // getMode方法结束
} // CosmosCommand类结束
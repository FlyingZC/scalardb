package com.scalar.db.schemaloader; // SchemaLoader集成测试基类的包声明

import static org.assertj.core.api.Assertions.assertThat; // 导入断言库,用于测试验证

import com.google.common.collect.ImmutableList; // 导入不可变列表工具类
import com.google.common.collect.ImmutableMap; // 导入不可变Map工具类
import com.google.gson.Gson; // 导入Gson库,用于JSON序列化和反序列化
import com.scalar.db.api.DistributedStorageAdmin; // 导入分布式存储管理接口,用于管理存储层表和命名空间
import com.scalar.db.api.DistributedTransactionAdmin; // 导入分布式事务管理接口,用于管理事务相关表和协调器表
import com.scalar.db.api.Scan.Ordering.Order; // 导入扫描排序枚举,用于定义聚簇键的排序方向
import com.scalar.db.api.TableMetadata; // 导入表元数据类,定义表的结构信息
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类,用于解析数据库配置
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.io.DataType; // 导入数据类型枚举,定义ScalarDB支持的各种数据类型
import com.scalar.db.service.StorageFactory; // 导入存储工厂类,用于创建存储管理实例
import com.scalar.db.service.TransactionFactory; // 导入事务工厂类,用于创建事务管理实例
import com.scalar.db.transaction.consensuscommit.Attribute; // 导入共识提交事务属性枚举,定义协调器表的列名
import com.scalar.db.transaction.consensuscommit.ConsensusCommitConfig; // 导入共识提交配置类,定义共识提交相关配置项
import com.scalar.db.transaction.consensuscommit.Coordinator; // 导入协调器类,定义两阶段提交协调器相关的表和元数据
import com.scalar.db.util.AdminTestUtils; // 导入管理测试工具类,提供测试辅助方法
import java.io.IOException; // 导入IO异常类,处理文件读写异常
import java.io.OutputStream; // 导入输出流接口,用于写入配置文件
import java.io.Writer; // 导入写入器接口,用于写入JSON文件
import java.nio.file.Files; // 导入文件工具类,用于文件操作
import java.nio.file.Path; // 导入路径接口,表示文件系统路径
import java.nio.file.Paths; // 导入路径工具类,用于创建路径对象
import java.util.Arrays; // 导入数组工具类
import java.util.Collections; // 导入集合工具类,用于创建不可变集合
import java.util.List; // 导入列表接口
import java.util.Map; // 导入Map接口
import java.util.Properties; // 导入属性类,用于存储配置键值对
import org.junit.jupiter.api.AfterAll; // 导入所有测试方法执行后的注解
import org.junit.jupiter.api.BeforeAll; // 导入所有测试方法执行前的注解
import org.junit.jupiter.api.BeforeEach; // 导入每个测试方法执行前的注解
import org.junit.jupiter.api.Test; // 导入测试方法注解
import org.junit.jupiter.api.TestInstance; // 导入测试实例生命周期注解
import org.slf4j.Logger; // 导入日志接口
import org.slf4j.LoggerFactory; // 导入日志工厂类,用于创建日志记录器

@TestInstance(TestInstance.Lifecycle.PER_CLASS) // 指定测试实例生命周期为每个测试类创建一次实例,用于在测试方法间共享状态
public abstract class SchemaLoaderIntegrationTestBase { // SchemaLoader集成测试抽象基类,提供通用的测试框架和测试数据,子类实现特定存储的配置和工具
  private static final Logger logger = // 声明日志记录器,用于记录测试过程中的信息和警告
      LoggerFactory.getLogger(SchemaLoaderIntegrationTestBase.class); // 创建基于当前类的日志记录器

  private static final String TEST_NAME = "schema_loader"; // 测试名称常量,用于生成唯一的命名空间名称
  private static final Path CONFIG_FILE_PATH = Paths.get("config.properties").toAbsolutePath(); // 配置文件路径常量,存储数据库配置信息
  private static final Path SCHEMA_FILE_PATH = Paths.get("schema.json").toAbsolutePath(); // Schema文件路径常量,存储初始表结构定义
  private static final Path ALTERED_SCHEMA_FILE_PATH = // 修改后的Schema文件路径常量,用于测试表结构变更
      Paths.get("altered_schema.json").toAbsolutePath();

  private static final String NAMESPACE_BASE_NAME = "int_test_"; // 命名空间基础名称常量,用于生成测试命名空间
  protected static final String TABLE_1 = "test_table1"; // 第一个测试表名常量,用于事务表测试
  protected static final String TABLE_2 = "test_table2"; // 第二个测试表名常量,用于存储表测试

  private DistributedStorageAdmin storageAdmin; // 存储管理器实例,用于管理存储层的表和命名空间操作
  private DistributedTransactionAdmin transactionAdmin; // 事务管理器实例,用于管理事务相关表和协调器表操作
  protected String namespace1; // 第一个命名空间名称,用于测试事务表,需要在子类中初始化
  protected String namespace2; // 第二个命名空间名称,用于测试存储表,需要在子类中初始化
  private String systemNamespaceName; // 系统命名空间名称,用于存储系统元数据表
  private AdminTestUtils adminTestUtils; // 管理测试工具实例,提供数据库特定的测试辅助方法

  private TableMetadata getTable1Metadata() { // 获取第一个测试表的元数据,该表包含事务相关字段和多种数据类型
    TableMetadata.Builder builder = // 创建表元数据构建器,用于逐步构建表结构
        TableMetadata.newBuilder() // 创建新的表元数据构建器实例
            .addPartitionKey("pk1") // 添加分区键pk1,用于数据分片
            .addClusteringKey("ck1", Order.DESC) // 添加聚簇键ck1并设置为降序排列,用于数据排序和范围查询
            .addClusteringKey("ck2", Order.ASC) // 添加聚簇键ck2并设置为升序排列,构成复合聚簇键
            .addColumn("pk1", DataType.INT) // 添加整数类型的pk1列
            .addColumn("ck1", DataType.INT) // 添加整数类型的ck1列
            .addColumn("ck2", DataType.TEXT) // 添加文本类型的ck2列
            .addColumn("col1", DataType.INT) // 添加整数类型的col1列,用于数据存储
            .addColumn("col2", DataType.BIGINT) // 添加长整型类型的col2列,用于存储大整数
            .addColumn("col3", DataType.FLOAT) // 添加浮点数类型的col3列,用于存储单精度浮点数
            .addColumn("col4", DataType.DOUBLE) // 添加双精度浮点数类型的col4列,用于存储高精度浮点数
            .addColumn("col5", DataType.TEXT) // 添加文本类型的col5列,用于存储字符串
            .addColumn("col6", DataType.BLOB) // 添加二进制大对象类型的col6列,用于存储二进制数据
            .addColumn("col7", DataType.BOOLEAN) // 添加布尔类型的col7列,用于存储真/假值
            .addColumn("col8", DataType.DATE) // 添加日期类型的col8列,用于存储日期(不包含时间)
            .addColumn("col9", DataType.TIME) // 添加时间类型的col9列,用于存储时间(不包含日期)
            .addColumn("col10", DataType.TIMESTAMPTZ); // 添加带时区的时间戳类型col10列,用于存储带时区的时间戳
    if (isTimestampTypeSupported()) { // 检查当前存储是否支持不带时区的时间戳类型
      builder.addColumn("col11", DataType.TIMESTAMP); // 如果支持,添加不带时区的时间戳类型col11列
    }

    builder.addSecondaryIndex("col1").addSecondaryIndex("col5"); // 为col1和col5列添加二级索引,用于加速基于这些列的查询
    return builder.build(); // 构建并返回完整的表元数据对象
  }

  private TableMetadata getTable2Metadata() { // 获取第二个测试表的元数据,该表结构较简单,用于存储表测试
    return TableMetadata.newBuilder() // 创建表元数据构建器
        .addPartitionKey("pk1") // 添加分区键pk1
        .addClusteringKey("ck1", Order.ASC) // 添加聚簇键ck1并设置为升序排列
        .addColumn("pk1", DataType.INT) // 添加整数类型的pk1列
        .addColumn("ck1", DataType.INT) // 添加整数类型的ck1列
        .addColumn("col1", DataType.INT) // 添加整数类型的col1列
        .addColumn("col2", DataType.BIGINT) // 添加长整型类型的col2列
        .addColumn("col3", DataType.FLOAT) // 添加浮点数类型的col3列
        .build(); // 构建并返回表元数据对象
  }

  @BeforeAll // 在所有测试方法执行前只执行一次的初始化方法
  public void beforeAll() throws Exception { // 测试类初始化方法,设置测试环境和创建必要的资源
    String testName = getTestName(); // 获取测试名称,用于生成唯一的命名空间
    initialize(testName); // 调用子类实现的初始化方法,进行特定存储的初始化
    namespace1 = getNamespaceBaseName() + testName + "1"; // 构建第一个命名空间名称
    namespace2 = getNamespaceBaseName() + testName + "2"; // 构建第二个命名空间名称
    Properties properties = getProperties(testName); // 获取测试属性配置,包含数据库连接信息
    writeConfigFile(properties); // 将配置写入配置文件,供SchemaLoader使用
    writeSchemaFile(SCHEMA_FILE_PATH, getSchemaJsonMap()); // 将初始schema写入JSON文件
    writeSchemaFile(ALTERED_SCHEMA_FILE_PATH, getAlteredSchemaJsonMap()); // 将修改后的schema写入JSON文件
    StorageFactory factory = StorageFactory.create(properties); // 创建存储工厂实例
    storageAdmin = factory.getStorageAdmin(); // 从工厂获取存储管理器,用于管理存储层表
    TransactionFactory transactionFactory = TransactionFactory.create(properties); // 创建事务工厂实例
    transactionAdmin = transactionFactory.getTransactionAdmin(); // 从工厂获取事务管理器,用于管理事务表
    systemNamespaceName = DatabaseConfig.getSystemNamespaceName(properties); // 获取系统命名空间名称
    adminTestUtils = getAdminTestUtils(testName); // 获取管理测试工具实例,提供特定存储的测试辅助方法
  }

  @BeforeEach // 在每个测试方法执行前执行的方法
  public void setUp() throws Exception { // 测试方法前置设置,清理可能存在的测试数据
    dropTablesIfExist(); // 删除可能存在的测试表和命名空间,确保测试环境干净
  }

  protected void initialize(String testName) throws Exception {} // 初始化方法,由子类实现,用于特定存储的初始化逻辑

  protected String getTestName() { // 获取测试名称,默认返回"schema_loader",子类可覆盖
    return TEST_NAME; // 返回测试名称常量
  }

  protected abstract Properties getProperties(String testName); // 抽象方法,由子类实现,返回特定存储的配置属性

  protected void writeConfigFile(Properties properties) throws IOException { // 将配置属性写入配置文件的方法
    try (OutputStream outputStream = Files.newOutputStream(CONFIG_FILE_PATH)) { // 创建文件输出流,使用try-with-resources确保流自动关闭
      properties.store(outputStream, null); // 将属性存储到输出流,null表示不写注释
    } // 输出流自动关闭
  }

  protected String getNamespaceBaseName() { // 获取命名空间基础名称,默认返回"int_test_"
    return NAMESPACE_BASE_NAME; // 返回命名空间基础名称常量
  }

  private String getCoordinatorNamespaceName() { // 获取协调器命名空间名称,用于存储事务协调器表
    return getProperties(getTestName()).getProperty(ConsensusCommitConfig.COORDINATOR_NAMESPACE); // 从配置中读取协调器命名空间配置
  }

  protected Map<String, String> storageOption() { // 获取存储选项,用于创建表时的额外配置
    return Collections.emptyMap(); // 返回空Map,默认不提供额外配置
  }

  protected abstract AdminTestUtils getAdminTestUtils(String testName); // 抽象方法,由子类实现,返回特定存储的管理测试工具

  protected Map<String, Object> getSchemaJsonMap() { // 获取初始schema的JSON映射,用于创建表结构定义
    return ImmutableMap.of( // 创建不可变Map,包含两个表的schema定义
        namespace1 + "." + TABLE_1, // 第一个表的标识,格式为"命名空间.表名"
            ImmutableMap.<String, Object>builder() // 创建第一个表的schema构建器
                .put("transaction", true) // 标记为事务表,需要创建事务相关的元数据
                .put("partition-key", Collections.singletonList("pk1")) // 定义分区键列表
                .put("clustering-key", Arrays.asList("ck1 DESC", "ck2 ASC")) // 定义聚簇键列表及排序方向
                .put( // 定义所有列及其数据类型
                    "columns",
                    ImmutableMap.<String, Object>builder() // 创建列定义构建器
                        .put("pk1", "INT") // 定义pk1列为整数类型
                        .put("ck1", "INT") // 定义ck1列为整数类型
                        .put("ck2", "TEXT") // 定义ck2列为文本类型
                        .put("col1", "INT") // 定义col1列为整数类型
                        .put("col2", "BIGINT") // 定义col2列为长整型
                        .put("col3", "FLOAT") // 定义col3列为浮点数类型
                        .put("col4", "DOUBLE") // 定义col4列为双精度浮点数类型
                        .put("col5", "TEXT") // 定义col5列为文本类型
                        .put("col6", "BLOB") // 定义col6列为二进制大对象类型
                        .put("col7", "BOOLEAN") // 定义col7列为布尔类型
                        .put("col8", "DATE") // 定义col8列为日期类型
                        .put("col9", "TIME") // 定义col9列为时间类型
                        .putAll( // 根据是否支持TIMESTAMP类型添加相应列
                            isTimestampTypeSupported() // 检查是否支持TIMESTAMP类型
                                ? ImmutableMap.of("col10", "TIMESTAMPTZ", "col11", "TIMESTAMP") // 如果支持,添加两个时间戳列
                                : ImmutableMap.of("col10", "TIMESTAMPTZ")) // 否则只添加带时区的时间戳列
                        .build()) // 完成列定义构建
                .put("secondary-index", Arrays.asList("col1", "col5")) // 定义二级索引列
                .build(), // 完成第一个表的schema构建
        namespace2 + "." + TABLE_2, // 第二个表的标识
            ImmutableMap.<String, Object>builder() // 创建第二个表的schema构建器
                .put("transaction", false) // 标记为非事务表,不需要创建事务元数据
                .put("partition-key", Collections.singletonList("pk1")) // 定义分区键列表
                .put("clustering-key", Collections.singletonList("ck1")) // 定义聚簇键列表
                .put( // 定义所有列及其数据类型
                    "columns",
                    ImmutableMap.of( // 创建列定义Map
                        "pk1", "INT", "ck1", "INT", "col1", "INT", "col2", "BIGINT", "col3", // 定义各列及其类型
                        "FLOAT")) // 定义col3列为浮点数类型
                .build()); // 完成第二个表的schema构建
  }

  protected Map<String, Object> getAlteredSchemaJsonMap() { // 获取修改后的schema的JSON映射,用于测试表结构变更
    return ImmutableMap.of( // 创建不可变Map,包含修改后的表schema定义
        namespace1 + "." + TABLE_1, // 第一个表的标识
        ImmutableMap.<String, Object>builder() // 创建第一个表的修改后schema构建器
            .put("transaction", true) // 保持为事务表
            .put("partition-key", Collections.singletonList("pk1")) // 保持分区键不变
            .put("clustering-key", Arrays.asList("ck1 DESC", "ck2 ASC")) // 保持聚簇键不变
            .put( // 定义所有列及其数据类型,包含新增列
                "columns",
                ImmutableMap.<String, Object>builder() // 创建列定义构建器
                    .put("pk1", "INT") // 保持原有列定义
                    .put("ck1", "INT") // 保持原有列定义
                    .put("ck2", "TEXT") // 保持原有列定义
                    .put("col1", "INT") // 保持原有列定义
                    .put("col2", "BIGINT") // 保持原有列定义
                    .put("col3", "FLOAT") // 保持原有列定义
                    .put("col4", "DOUBLE") // 保持原有列定义
                    .put("col5", "TEXT") // 保持原有列定义
                    .put("col6", "BLOB") // 保持原有列定义
                    .put("col7", "BOOLEAN") // 保持原有列定义
                    .put("col8", "DATE") // 保持原有列定义
                    .put("col9", "TIME") // 保持原有列定义
                    .putAll( // 根据是否支持TIMESTAMP类型添加相应列
                        isTimestampTypeSupported() // 检查是否支持TIMESTAMP类型
                            ? ImmutableMap.of("col10", "TIMESTAMPTZ", "col11", "TIMESTAMP") // 如果支持,添加两个时间戳列
                            : ImmutableMap.of("col10", "TIMESTAMPTZ")) // 否则只添加带时区的时间戳列
                    .put("col12", "INT") // 新增col12整数列
                    .put("col13", "BLOB") // 新增col13二进制列
                    .build()) // 完成列定义构建
            .put("secondary-index", Arrays.asList("col3", "col12")) // 修改二级索引,删除col1和col5,添加col3和col12
            .put("compaction-strategy", "LCS") // 指定压缩策略为LCS(Leveled Compaction Strategy)
            .put("network-strategy", "SimpleStrategy") // 指定网络拓扑策略为SimpleStrategy
            .put("replication-factor", "1") // 指定复制因子为1
            .build(), // 完成第一个表的修改后schema构建
        namespace2 + "." + TABLE_2, // 第二个表的标识
        ImmutableMap.<String, Object>builder() // 创建第二个表的修改后schema构建器
            .put("transaction", false) // 保持为非事务表
            .put("partition-key", Collections.singletonList("pk1")) // 保持分区键不变
            .put("clustering-key", Collections.singletonList("ck1")) // 保持聚簇键不变
            .put( // 定义所有列及其数据类型,包含新增列
                "columns",
                ImmutableMap.of( // 创建列定义Map
                    "pk1", "INT", "ck1", "INT", "col1", "INT", "col2", "BIGINT", "col3", // 保持原有列定义
                    "FLOAT", "col4", "TEXT")) // 新增col4文本列
            .put("network-strategy", "SimpleStrategy") // 指定网络拓扑策略为SimpleStrategy
            .put("replication-factor", "1") // 指定复制因子为1
            .build()); // 完成第二个表的修改后schema构建
  }

  protected void writeSchemaFile(Path schemaFilePath, Map<String, Object> schemaJsonMap) // 将schema映射写入JSON文件的方法
      throws IOException { // 声明可能抛出IO异常
    Gson gson = new Gson(); // 创建Gson实例,用于JSON序列化
    try (Writer writer = Files.newBufferedWriter(schemaFilePath)) { // 创建缓冲写入器,使用try-with-resources确保自动关闭
      gson.toJson(schemaJsonMap, writer); // 将schema映射转换为JSON并写入文件
    } // 写入器自动关闭
  }

  protected List<String> getCommandArgsForCreation(Path configFilePath, Path schemaFilePath) // 获取创建表的命令行参数列表
      throws Exception { // 声明可能抛出异常
    return ImmutableList.of( // 创建不可变列表,包含创建表所需的命令行参数
        "--config", configFilePath.toString(), "--schema-file", schemaFilePath.toString()); // 添加配置文件和schema文件参数
  }

  protected List<String> getCommandArgsForCreationWithCoordinator( // 获取创建表(包含协调器)的命令行参数列表
      Path configFilePath, Path schemaFilePath) throws Exception { // 声明可能抛出异常
    return ImmutableList.<String>builder() // 创建不可变列表构建器
        .addAll(getCommandArgsForCreation(configFilePath, schemaFilePath)) // 添加创建表的基本参数
        .add("--coordinator") // 添加coordinator参数,指示同时创建协调器表
        .build(); // 构建并返回参数列表
  }

  protected List<String> getCommandArgsForReparation(Path configFilePath, Path schemaFilePath) { // 获取修复表的命令行参数列表
    return ImmutableList.of( // 创建不可变列表,包含修复表所需的命令行参数
        "--config",
        configFilePath.toString(),
        "--schema-file",
        schemaFilePath.toString(),
        "--repair-all"); // 添加repair-all参数,指示修复所有表
  }

  protected List<String> getCommandArgsForReparationWithCoordinator( // 获取修复表(包含协调器)的命令行参数列表
      Path configFilePath, Path schemaFilePath) { // 接受配置文件路径和schema文件路径
    return ImmutableList.<String>builder() // 创建不可变列表构建器
        .addAll(getCommandArgsForReparation(configFilePath, schemaFilePath)) // 添加修复表的基本参数
        .add("--coordinator") // 添加coordinator参数,指示同时修复协调器表
        .build(); // 构建并返回参数列表
  }

  protected List<String> getCommandArgsForDeletion(Path configFilePath, Path schemaFilePath) // 获取删除表的命令行参数列表
      throws Exception { // 声明可能抛出异常
    return ImmutableList.<String>builder() // 创建不可变列表构建器
        .addAll(getCommandArgsForCreation(configFilePath, schemaFilePath)) // 添加创建表的基本参数
        .add("-D") // 添加-D参数,指示删除操作
        .build(); // 构建并返回参数列表
  }

  protected List<String> getCommandArgsForDeletionWithCoordinator( // 获取删除表(包含协调器)的命令行参数列表
      Path configFilePath, Path schemaFilePath) throws Exception { // 声明可能抛出异常
    return ImmutableList.<String>builder() // 创建不可变列表构建器
        .addAll(getCommandArgsForCreationWithCoordinator(configFilePath, schemaFilePath)) // 添加创建表(含协调器)的参数
        .add("-D") // 添加-D参数,指示删除操作
        .build(); // 构建并返回参数列表
  }

  protected List<String> getCommandArgsForAlteration(Path configFilePath, Path schemaFilePath) // 获取修改表结构的命令行参数列表
      throws Exception { // 声明可能抛出异常
    return ImmutableList.<String>builder() // 创建不可变列表构建器
        .addAll(getCommandArgsForCreation(configFilePath, schemaFilePath)) // 添加创建表的基本参数
        .add("--alter") // 添加--alter参数,指示修改表结构
        .build(); // 构建并返回参数列表
  }

  protected List<String> getCommandArgsForUpgrade(Path configFilePath) { // 获取升级schema的命令行参数列表
    return ImmutableList.of("--config", configFilePath.toString(), "--upgrade"); // 创建不可变列表,包含配置文件和升级参数
  }

  @AfterAll // 在所有测试方法执行后只执行一次的清理方法
  public void afterAll() throws Exception { // 测试类清理方法,释放资源并删除临时文件
    try { // 尝试删除测试表
      dropTablesIfExist(); // 删除可能存在的测试表和命名空间
    } catch (Exception e) { // 捕获删除过程中的异常
      logger.warn("Failed to drop tables", e); // 记录警告日志
    }

    try { // 尝试关闭存储管理器
      if (storageAdmin != null) { // 检查存储管理器是否已创建
        storageAdmin.close(); // 关闭存储管理器,释放连接资源
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close storage admin", e); // 记录警告日志
    }

    try { // 尝试关闭事务管理器
      if (transactionAdmin != null) { // 检查事务管理器是否已创建
        transactionAdmin.close(); // 关闭事务管理器,释放连接资源
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close transaction admin", e); // 记录警告日志
    }

    try { // 尝试关闭管理测试工具
      if (adminTestUtils != null) { // 检查管理测试工具是否已创建
        adminTestUtils.close(); // 关闭管理测试工具,释放资源
      }
    } catch (Exception e) { // 捕获关闭过程中的异常
      logger.warn("Failed to close admin test utils", e); // 记录警告日志
    }

    // Delete the files // 注释说明接下来的操作是删除临时文件
    Files.delete(CONFIG_FILE_PATH); // 删除配置文件
    Files.delete(SCHEMA_FILE_PATH); // 删除schema文件
    Files.delete(ALTERED_SCHEMA_FILE_PATH); // 删除修改后的schema文件
  }

  private void dropTablesIfExist() throws ExecutionException { // 如果存在则删除测试表和命名空间
    transactionAdmin.dropTable(namespace1, TABLE_1, true); // 删除事务表1,true表示如果不存在也不报错
    transactionAdmin.dropNamespace(namespace1, true); // 删除事务命名空间1
    transactionAdmin.dropCoordinatorTables(true); // 删除协调器表,true表示如果不存在也不报错
    waitForCreationIfNecessary(); // 等待删除操作完成(某些存储需要时间)
    storageAdmin.dropTable(namespace2, TABLE_2, true); // 删除存储表2
    storageAdmin.dropNamespace(namespace2, true); // 删除存储命名空间2
  }

  protected boolean couldFailToReadNamespaceAfterDeletingTable() { // 判断删除表后读取命名空间是否可能失败
    return false; // 默认返回false,子类可覆盖以处理特定存储的特殊情况
  }

  @Test // 测试方法注解
  public void createTablesThenDeleteTables_ShouldExecuteProperly() throws Exception { // 测试创建表后删除表的完整流程
    createTables_ShouldCreateTables(); // 调用创建表测试方法
    waitForCreationIfNecessary(); // 等待创建操作完成
    deleteTables_ShouldDeleteTables(); // 调用删除表测试方法
  }

  private void createTables_ShouldCreateTables() throws Exception { // 测试创建表是否成功
    // Act // 注释标识测试动作部分
    int exitCode = executeWithArgs(getCommandArgsForCreation(CONFIG_FILE_PATH, SCHEMA_FILE_PATH)); // 执行创建表命令并获取退出码

    // Assert // 注释标识测试断言部分
    assertThat(exitCode).isEqualTo(0); // 验证退出码为0,表示命令执行成功
    assertThat(transactionAdmin.tableExists(namespace1, TABLE_1)).isTrue(); // 验证事务表1已创建
    assertThat(storageAdmin.tableExists(namespace2, TABLE_2)).isTrue(); // 验证存储表2已创建
    assertThat(transactionAdmin.coordinatorTablesExist()).isFalse(); // 验证协调器表未创建(因为没有使用--coordinator参数)
  }

  private void deleteTables_ShouldDeleteTables() throws Exception { // 测试删除表是否成功
    // Act // 注释标识测试动作部分
    int exitCode = executeWithArgs(getCommandArgsForDeletion(CONFIG_FILE_PATH, SCHEMA_FILE_PATH)); // 执行删除表命令并获取退出码
    // This retry that is basically only for YugabyteDB is inconsistent with other test cases. // 注释说明重试逻辑主要是为了处理YugabyteDB的特殊情况
    // But, without this, we need a very long wait, resulting in long duration in total. // 如果不重试,需要很长的等待时间
    // This workaround can be removed if the catalog version mismatch issue is mitigated in the // 如果目录版本不匹配问题在未来得到缓解,可以移除此变通方案
    // future. // 注释结束
    if (exitCode != 0 && couldFailToReadNamespaceAfterDeletingTable()) { // 如果删除失败且存储可能存在读取问题
      exitCode = executeWithArgs(getCommandArgsForDeletion(CONFIG_FILE_PATH, SCHEMA_FILE_PATH)); // 重试删除操作
    }

    // Assert // 注释标识测试断言部分
    assertThat(exitCode).isEqualTo(0); // 验证退出码为0,表示命令执行成功
    waitForCreationIfNecessary(); // 等待删除操作完成
    assertThat(transactionAdmin.tableExists(namespace1, TABLE_1)).isFalse(); // 验证事务表1已删除
    assertThat(storageAdmin.tableExists(namespace2, TABLE_2)).isFalse(); // 验证存储表2已删除
    assertThat(transactionAdmin.coordinatorTablesExist()).isFalse(); // 验证协调器表不存在
  }

  @Test // 测试方法注解
  public void createTablesThenDeleteTablesWithCoordinator_ShouldExecuteProperly() throws Exception { // 测试创建表(含协调器)后删除表的完整流程
    createTables_ShouldCreateTablesWithCoordinator(); // 调用创建表(含协调器)测试方法
    waitForCreationIfNecessary(); // 等待创建操作完成
    deleteTables_ShouldDeleteTablesWithCoordinator(); // 调用删除表(含协调器)测试方法
  }

  @Test // 测试方法注解
  public void createTablesThenDropTablesThenRepairAllWithoutCoordinator_ShouldExecuteProperly() // 测试创建表后删除表再修复(不含协调器)的流程
      throws Exception { // 声明可能抛出异常
    // Arrange // 注释标识测试准备部分
    int exitCodeCreation = // 执行创建表命令
        executeWithArgs(getCommandArgsForCreation(CONFIG_FILE_PATH, SCHEMA_FILE_PATH)); // 获取创建命令的退出码
    assertThat(exitCodeCreation).isZero(); // 验证创建成功
    adminTestUtils.dropNamespacesTable(); // 使用测试工具删除命名空间表
    adminTestUtils.dropTable(namespace1, TABLE_1); // 删除事务表1
    adminTestUtils.dropNamespace(namespace1); // 删除事务命名空间1

    // Act // 注释标识测试动作部分
    int exitCodeReparation = // 执行修复命令
        executeWithArgs(getCommandArgsForReparation(CONFIG_FILE_PATH, SCHEMA_FILE_PATH)); // 获取修复命令的退出码

    // Assert // 注释标识测试断言部分
    assertThat(exitCodeReparation).isZero(); // 验证修复成功
    waitForCreationIfNecessary(); // 等待修复操作完成
    assertThat(adminTestUtils.namespaceExists(namespace1)).isTrue(); // 验证命名空间1存在
    assertThat(adminTestUtils.namespaceExists(namespace2)).isTrue(); // 验证命名空间2存在
    assertThat(transactionAdmin.namespaceExists(namespace1)).isTrue(); // 验证事务命名空间1存在
    assertThat(storageAdmin.namespaceExists(namespace2)).isTrue(); // 验证存储命名空间2存在
    assertThat(adminTestUtils.tableExists(namespace1, TABLE_1)).isTrue(); // 验证事务表1存在
    assertThat(adminTestUtils.tableExists(namespace2, TABLE_2)).isTrue(); // 验证存储表2存在
    assertThat(transactionAdmin.getTableMetadata(namespace1, TABLE_1)) // 验证事务表1的元数据
        .isEqualTo(getTable1Metadata()); // 与预期元数据一致
    assertThat(storageAdmin.getTableMetadata(namespace2, TABLE_2)).isEqualTo(getTable2Metadata()); // 验证存储表2的元数据与预期一致
    assertThat(adminTestUtils.areTableAndMetadataForCoordinatorTablesPresent()).isFalse(); // 验证协调器表不存在
  }

  @Test // 测试方法注解
  public void createTablesThenDropTablesThenRepairAllWithCoordinator_ShouldExecuteProperly() // 测试创建表后删除表再修复(含协调器)的流程
      throws Exception { // 声明可能抛出异常
    // Arrange // 注释标识测试准备部分
    int exitCodeCreation = // 执行创建表(含协调器)命令
        executeWithArgs(
            getCommandArgsForCreationWithCoordinator(CONFIG_FILE_PATH, SCHEMA_FILE_PATH)); // 获取创建命令的退出码
    assertThat(exitCodeCreation).isZero(); // 验证创建成功
    adminTestUtils.dropMetadataTable(); // 使用测试工具删除元数据表
    adminTestUtils.dropTable(namespace1, TABLE_1); // 删除事务表1
    adminTestUtils.dropNamespace(namespace1); // 删除事务命名空间1

    // Act // 注释标识测试动作部分
    int exitCodeReparation = // 执行修复(含协调器)命令
        executeWithArgs(
            getCommandArgsForReparationWithCoordinator(CONFIG_FILE_PATH, SCHEMA_FILE_PATH)); // 获取修复命令的退出码

    // Assert // 注释标识测试断言部分
    assertThat(exitCodeReparation).isZero(); // 验证修复成功
    waitForCreationIfNecessary(); // 等待修复操作完成
    assertThat(adminTestUtils.namespaceExists(namespace1)).isTrue(); // 验证命名空间1存在
    assertThat(adminTestUtils.namespaceExists(namespace2)).isTrue(); // 验证命名空间2存在
    assertThat(transactionAdmin.namespaceExists(namespace1)).isTrue(); // 验证事务命名空间1存在
    assertThat(storageAdmin.namespaceExists(namespace2)).isTrue(); // 验证存储命名空间2存在
    assertThat(adminTestUtils.tableExists(namespace1, TABLE_1)).isTrue(); // 验证事务表1存在
    assertThat(adminTestUtils.tableExists(namespace2, TABLE_2)).isTrue(); // 验证存储表2存在
    assertThat(transactionAdmin.getTableMetadata(namespace1, TABLE_1)) // 验证事务表1的元数据
        .isEqualTo(getTable1Metadata()); // 与预期元数据一致
    assertThat(storageAdmin.getTableMetadata(namespace2, TABLE_2)).isEqualTo(getTable2Metadata()); // 验证存储表2的元数据与预期一致
    assertThat(adminTestUtils.areTableAndMetadataForCoordinatorTablesPresent()).isTrue(); // 验证协调器表存在
  }

  @Test // 测试方法注解
  public void createTableThenAlterTables_ShouldExecuteProperly() throws Exception { // 测试创建表后修改表结构的流程
    // Arrange // 注释标识测试准备部分
    int exitCodeCreation = // 执行创建表(含协调器)命令
        executeWithArgs(
            getCommandArgsForCreationWithCoordinator(CONFIG_FILE_PATH, SCHEMA_FILE_PATH)); // 获取创建命令的退出码
    assertThat(exitCodeCreation).isZero(); // 验证创建成功

    TableMetadata expectedTable1Metadata = // 构建预期的表1修改后元数据
        TableMetadata.newBuilder(getTable1Metadata()) // 基于原始元数据构建
            .addColumn("col12", DataType.INT) // 添加col12整数列
            .addColumn("col13", DataType.BLOB) // 添加col13二进制列
            .removeSecondaryIndex("col1") // 删除col1的二级索引
            .removeSecondaryIndex("col5") // 删除col5的二级索引
            .addSecondaryIndex("col3") // 添加col3的二级索引
            .addSecondaryIndex("col12") // 添加col12的二级索引
            .build(); // 构建元数据对象
    TableMetadata expectedTable2Metadata = // 构建预期的表2修改后元数据
        TableMetadata.newBuilder(getTable2Metadata()).addColumn("col4", DataType.TEXT).build(); // 添加col4文本列

    // Act // 注释标识测试动作部分
    int exitCodeAlteration = // 执行修改表结构命令
        executeWithArgs(getCommandArgsForAlteration(CONFIG_FILE_PATH, ALTERED_SCHEMA_FILE_PATH)); // 获取修改命令的退出码

    // Assert // 注释标识测试断言部分
    assertThat(exitCodeAlteration).isZero(); // 验证修改成功
    assertThat(transactionAdmin.getTableMetadata(namespace1, TABLE_1)) // 验证事务表1的元数据
        .isEqualTo(expectedTable1Metadata); // 与预期元数据一致
    assertThat(storageAdmin.getTableMetadata(namespace2, TABLE_2)) // 验证存储表2的元数据
        .isEqualTo(expectedTable2Metadata); // 与预期元数据一致
  }

  @Test // 测试方法注解
  public void createThenDropNamespacesTableThenUpgrade_ShouldCreateNamespacesTableCorrectly() // 测试创建表后删除命名空间表再升级的流程
      throws Exception { // 声明可能抛出异常
    // Arrange // 注释标识测试准备部分
    int exitCodeCreation = // 执行创建表(含协调器)命令
        executeWithArgs(
            getCommandArgsForCreationWithCoordinator(CONFIG_FILE_PATH, SCHEMA_FILE_PATH)); // 获取创建命令的退出码
    assertThat(exitCodeCreation).isZero(); // 验证创建成功
    adminTestUtils.dropNamespacesTable(); // 使用测试工具删除命名空间表

    // Act // 注释标识测试动作部分
    int exitCodeUpgrade = executeWithArgs(getCommandArgsForUpgrade(CONFIG_FILE_PATH)); // 执行升级命令并获取退出码

    // Assert // 注释标识测试断言部分
    assertThat(exitCodeUpgrade).isZero(); // 验证升级成功
    waitForCreationIfNecessary(); // 等待升级操作完成
    assertThat(transactionAdmin.getNamespaceNames()) // 验证事务管理器中的命名空间列表
        .containsOnly(namespace1, namespace2, systemNamespaceName); // 只包含两个测试命名空间和系统命名空间
  }

  private void createTables_ShouldCreateTablesWithCoordinator() throws Exception { // 测试创建表(含协调器)是否成功
    // Act // 注释标识测试动作部分
    int exitCode = // 执行创建表(含协调器)命令
        executeWithArgs(
            getCommandArgsForCreationWithCoordinator(CONFIG_FILE_PATH, SCHEMA_FILE_PATH)); // 获取退出码

    // Assert // 注释标识测试断言部分
    assertThat(exitCode).isEqualTo(0); // 验证退出码为0,表示命令执行成功
    assertThat(transactionAdmin.tableExists(namespace1, TABLE_1)).isTrue(); // 验证事务表1已创建
    assertThat(storageAdmin.tableExists(namespace2, TABLE_2)).isTrue(); // 验证存储表2已创建
    assertThat(transactionAdmin.coordinatorTablesExist()).isTrue(); // 验证协调器表已创建
  }

  @Test // 测试方法注解
  public void upgrade_WithOldCoordinatorTableSchema_ShouldProperlyUpdateTheSchema() // 测试升级旧版本协调器表schema的流程
      throws ExecutionException { // 声明可能抛出存储执行异常
    // Arrange // 注释标识测试准备部分
    TableMetadata oldCoordinatorTableMetadata = // 构建旧的协调器表元数据(缺少tx_child_ids列)
        TableMetadata.newBuilder()
            .addColumn(Attribute.ID, DataType.TEXT) // 添加ID列(文本类型)
            // `tx_child_ids` is missing. // 注释说明缺少tx_child_ids列
            .addColumn(Attribute.STATE, DataType.INT) // 添加STATE列(整数类型)
            .addColumn(Attribute.CREATED_AT, DataType.BIGINT) // 添加CREATED_AT列(长整型)
            .addPartitionKey(Attribute.ID) // 添加ID作为分区键
            .build(); // 构建元数据对象

    storageAdmin.createNamespace(getCoordinatorNamespaceName(), storageOption()); // 创建协调器命名空间
    storageAdmin.createTable( // 创建旧的协调器表
        getCoordinatorNamespaceName(), // 指定命名空间
        Coordinator.TABLE, // 指定表名
        oldCoordinatorTableMetadata, // 使用旧的元数据
        storageOption()); // 使用存储选项

    // Act // 注释标识测试动作部分
    waitForCreationIfNecessary(); // 等待表创建完成
    int exitCode = executeWithArgs(getCommandArgsForUpgrade(CONFIG_FILE_PATH)); // 执行升级命令并获取退出码

    // Assert // 注释标识测试断言部分
    assertThat(exitCode).isEqualTo(0); // 验证退出码为0,表示升级成功
    waitForCreationIfNecessary(); // 等待升级操作完成
    assertThat(transactionAdmin.coordinatorTablesExist()).isTrue(); // 验证协调器表存在
    assertThat(storageAdmin.getTableMetadata(getCoordinatorNamespaceName(), Coordinator.TABLE)) // 验证协调器表的元数据
        .isEqualTo(Coordinator.TABLE_METADATA); // 与预期的协调器表元数据一致(包含tx_child_ids列)
  }

  private void deleteTables_ShouldDeleteTablesWithCoordinator() throws Exception { // 测试删除表(含协调器)是否成功
    // Act // 注释标识测试动作部分
    int exitCode = // 执行删除表(含协调器)命令
        executeWithArgs(
            getCommandArgsForDeletionWithCoordinator(CONFIG_FILE_PATH, SCHEMA_FILE_PATH)); // 获取退出码

    // Assert // 注释标识测试断言部分
    assertThat(exitCode).isEqualTo(0); // 验证退出码为0,表示命令执行成功
    assertThat(transactionAdmin.tableExists(namespace1, TABLE_1)).isFalse(); // 验证事务表1已删除
    assertThat(storageAdmin.tableExists(namespace2, TABLE_2)).isFalse(); // 验证存储表2已删除
    assertThat(transactionAdmin.coordinatorTablesExist()).isFalse(); // 验证协调器表已删除
  }

  private int executeWithArgs(List<String> args) { // 执行SchemaLoader命令并返回退出码
    return SchemaLoader.mainInternal(args.toArray(new String[0])); // 调用SchemaLoader的mainInternal方法执行命令
  }

  protected void waitForCreationIfNecessary() { // 等待创建操作完成的方法,由子类根据需要实现
    // Do nothing // 默认不等待,子类可以覆盖以实现等待逻辑
  }

  protected boolean isTimestampTypeSupported() { // 检查是否支持TIMESTAMP类型
    return true; // 默认返回true,子类可以覆盖以返回特定存储的支持情况
  }
}
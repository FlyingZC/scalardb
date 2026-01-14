package com.scalar.db.storage.jdbc;

import com.google.common.collect.ImmutableMap;
import com.google.common.util.concurrent.Uninterruptibles;
import com.scalar.db.api.TableMetadata;
import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.io.DataType;
import com.scalar.db.schemaloader.SchemaLoaderImportWithMetadataDecouplingIntegrationTestBase;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.condition.DisabledIf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@DisabledIf("isSqliteOrOracle") // 当测试环境为SQLite或Oracle时禁用该测试类
public class JdbcSchemaLoaderImportWithMetadataDecouplingIntegrationTest // JDBC数据库Schema加载器导入与元数据解耦集成测试类，用于验证在不同JDBC数据库（MySQL、PostgreSQL、SQL Server、DB2等）中导入现有表时的元数据解耦功能
    extends SchemaLoaderImportWithMetadataDecouplingIntegrationTestBase { // 继承自Schema导入与元数据解耦集成测试基类，复用通用的测试逻辑

  private static final Logger logger = // 日志记录器，用于记录测试过程中的警告和异常信息
      LoggerFactory.getLogger(JdbcSchemaLoaderImportWithMetadataDecouplingIntegrationTest.class); // 获取当前类的日志记录器实例

  private JdbcAdminImportTestUtils testUtils; // JDBC管理导入测试工具类，用于执行SQL语句、管理测试表等数据库操作
  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略对象，封装了不同数据库（MySQL、PostgreSQL等）的特定行为和语法差异

  @Override // 重写父类方法，获取测试所需的数据库配置属性
  protected Properties getProperties(String testName) { // 根据测试名称获取数据库属性配置，用于初始化测试环境
    Properties properties = JdbcEnv.getProperties(testName); // 从JdbcEnv获取基础数据库配置属性，包括连接信息等
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 根据属性创建JdbcConfig配置对象，封装JDBC相关配置
    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建对应的数据库引擎策略对象，用于处理不同数据库的特定行为
    testUtils = new JdbcAdminImportTestUtils(properties); // 初始化JDBC管理导入测试工具类，用于后续的SQL执行和表管理操作

    // Set the isolation level for consistency reads for virtual tables // 为虚拟表的一致性读取设置隔离级别
    properties.setProperty( // 设置事务隔离级别属性
        JdbcConfig.ISOLATION_LEVEL, // 指定隔离级别的配置键名
        JdbcTestUtils.getIsolationLevel( // 获取适合当前数据库引擎的隔离级别枚举值
                rdbEngine.getMinimumIsolationLevelForConsistentVirtualTableRead()) // 根据数据库引擎获取虚拟表一致性读取所需的最小隔离级别
            .name()); // 将隔离级别枚举转换为其字符串名称

    return properties; // 返回配置好的属性对象，供测试框架使用
  }

  @SuppressFBWarnings("SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE") // 抑制FindBugs警告，允许使用非恒定SQL字符串执行
  @Override // 重写父类方法，创建可导入的测试表
  protected void createImportableTable(String namespace, String table) throws Exception { // 在指定命名空间下创建一个可被ScalarDB导入的表，包含不同数据库的特定语法
    String sql; // 用于存储构建的CREATE TABLE SQL语句

    if (JdbcTestUtils.isMysql(rdbEngine)) { // 判断当前数据库引擎是否为MySQL
      sql = // 构建MySQL特定的建表SQL语句
          "CREATE TABLE " // SQL建表语句开始
              + rdbEngine.encloseFullTableName(namespace, table) // 添加完整表名（包含命名空间），使用数据库特定的引号包裹
              + "(" // 开始列定义
              + rdbEngine.enclose("pk") // 主键列名，使用数据库特定的引号包裹
              + " CHAR(8)," // 主键列类型为CHAR(8)，固定长度8字符
              + rdbEngine.enclose("col1") // 第一列列名
              + " CHAR(8)," // 第一列类型为CHAR(8)
              + rdbEngine.enclose("col2") // 第二列列名
              + " DATETIME," // 第二列类型为DATETIME，用于测试类型映射
              + "PRIMARY KEY(" // 定义主键约束
              + rdbEngine.enclose("pk") // 指定pk列为主键
              + "))"; // 结束列定义和建表语句
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle
      sql = // 构建Oracle特定的建表SQL语句
          "CREATE TABLE " // SQL建表语句开始
              + rdbEngine.encloseFullTableName(namespace, table) // 添加完整表名
              + "(" // 开始列定义
              + rdbEngine.enclose("pk") // 主键列名
              + " CHAR(8)," // 主键列类型为CHAR(8)
              + rdbEngine.enclose("col1") // 第一列列名
              + " CHAR(8)," // 第一列类型为CHAR(8)
              + rdbEngine.enclose("col2") // 第二列列名
              + " DATE," // 第二列类型为DATE，Oracle中DATE包含时间部分，用于测试类型映射
              + "PRIMARY KEY(" // 定义主键约束
              + rdbEngine.enclose("pk") // 指定pk列为主键
              + "))"; // 结束列定义和建表语句
    } else if (JdbcTestUtils.isPostgresql(rdbEngine) || JdbcTestUtils.isSqlServer(rdbEngine)) { // 判断当前数据库引擎是否为PostgreSQL或SQL Server
      sql = // 构建PostgreSQL/SQL Server特定的建表SQL语句
          "CREATE TABLE " // SQL建表语句开始
              + rdbEngine.encloseFullTableName(namespace, table) // 添加完整表名
              + "(" // 开始列定义
              + rdbEngine.enclose("pk") // 主键列名
              + " CHAR(8)," // 主键列类型为CHAR(8)
              + rdbEngine.enclose("col1") // 第一列列名
              + " CHAR(8)," // 第一列类型为CHAR(8)
              + "PRIMARY KEY(" // 定义主键约束
              + rdbEngine.enclose("pk") // 指定pk列为主键
              + "))"; // 结束列定义和建表语句
    } else if (JdbcTestUtils.isDb2(rdbEngine)) { // 判断当前数据库引擎是否为DB2
      sql = // 构建DB2特定的建表SQL语句
          "CREATE TABLE " // SQL建表语句开始
              + rdbEngine.encloseFullTableName(namespace, table) // 添加完整表名
              + "(" // 开始列定义
              + rdbEngine.enclose("pk") // 主键列名
              + " CHAR(8) NOT NULL," // 主键列类型为CHAR(8)且不允许为空
              + rdbEngine.enclose("col1") // 第一列列名
              + " CHAR(8)," // 第一列类型为CHAR(8)
              + rdbEngine.enclose("col2") // 第二列列名
              + " TIMESTAMP," // 第二列类型为TIMESTAMP，用于测试类型映射
              + "PRIMARY KEY(" // 定义主键约束
              + rdbEngine.enclose("pk") // 指定pk列为主键
              + "))"; // 结束列定义和建表语句
    } else { // 不支持的数据库类型
      throw new AssertionError(); // 抛出断言错误，表示遇到了未处理的数据库类型
    }

    testUtils.execute(sql); // 执行构建好的SQL语句，在数据库中创建表
  }

  @Override // 重写父类方法，获取可导入表的列类型覆盖映射
  protected Map<String, DataType> getImportableTableOverrideColumnsType() { // 返回一个映射，指定哪些列需要覆盖默认的数据类型映射以及覆盖后的类型
    // col1 type override confirms overriding with the default data type mapping does not fail // col1类型覆盖验证使用默认数据类型映射覆盖不会失败
    // col2 really performs a type override // col2真正执行类型覆盖操作
    if (JdbcTestUtils.isMysql(rdbEngine)) { // 判断当前数据库引擎是否为MySQL
      return ImmutableMap.of("col1", DataType.TEXT, "col2", DataType.TIMESTAMPTZ); // 返回不可变映射，col1覆盖为TEXT类型（验证默认映射），col2覆盖为带时区的时间戳类型
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle
      return ImmutableMap.of("col1", DataType.TEXT, "col2", DataType.TIMESTAMP); // 返回不可变映射，col1覆盖为TEXT类型，col2覆盖为TIMESTAMP类型（Oracle的DATE映射）
    } else if (JdbcTestUtils.isPostgresql(rdbEngine) || JdbcTestUtils.isSqlServer(rdbEngine)) { // 判断当前数据库引擎是否为PostgreSQL或SQL Server
      return ImmutableMap.of("col1", DataType.TEXT); // 返回不可变映射，仅col1覆盖为TEXT类型（验证默认映射）
    } else if (JdbcTestUtils.isDb2(rdbEngine)) { // 判断当前数据库引擎是否为DB2
      return ImmutableMap.of("col1", DataType.TEXT, "col2", DataType.TIMESTAMPTZ); // 返回不可变映射，col1覆盖为TEXT类型，col2覆盖为带时区的时间戳类型
    } else { // 不支持的数据库类型
      throw new AssertionError(); // 抛出断言错误，表示遇到了未处理的数据库类型
    }
  }

  @Override // 重写父类方法，获取可导入表的预期元数据
  protected TableMetadata getImportableTableMetadata(boolean hasTypeOverride) { // 根据是否应用类型覆盖，返回表的预期元数据定义
    TableMetadata.Builder metadata = TableMetadata.newBuilder(); // 创建表元数据构建器，用于构建表的元数据结构
    metadata.addPartitionKey("pk"); // 添加pk列作为分区键，ScalarDB使用分区键进行数据分片
    metadata.addColumn("pk", DataType.TEXT); // 添加pk列定义，类型为TEXT
    metadata.addColumn("col1", DataType.TEXT); // 添加col1列定义，类型为TEXT

    if (JdbcTestUtils.isMysql(rdbEngine)) { // 判断当前数据库引擎是否为MySQL
      return metadata // 返回构建的元数据
          .addColumn("col2", hasTypeOverride ? DataType.TIMESTAMPTZ : DataType.TIMESTAMP) // 添加col2列，根据是否覆盖类型选择带时区时间戳或普通时间戳
          .build(); // 构建最终的TableMetadata对象
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle
      return metadata // 返回构建的元数据
          .addColumn("col2", hasTypeOverride ? DataType.TIMESTAMP : DataType.DATE) // 添加col2列，根据是否覆盖类型选择TIMESTAMP或DATE
          .build(); // 构建最终的TableMetadata对象
    } else if (JdbcTestUtils.isPostgresql(rdbEngine) || JdbcTestUtils.isSqlServer(rdbEngine)) { // 判断当前数据库引擎是否为PostgreSQL或SQL Server
      return metadata.build(); // 直接返回构建的元数据（这些数据库的测试表没有col2列）
    } else if (JdbcTestUtils.isDb2(rdbEngine)) { // 判断当前数据库引擎是否为DB2
      return metadata // 返回构建的元数据
          .addColumn("col2", hasTypeOverride ? DataType.TIMESTAMPTZ : DataType.TIMESTAMP) // 添加col2列，根据是否覆盖类型选择带时区时间戳或普通时间戳
          .build(); // 构建最终的TableMetadata对象
    } else { // 不支持的数据库类型
      throw new AssertionError(); // 抛出断言错误，表示遇到了未处理的数据库类型
    }
  }

  @SuppressFBWarnings("SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE") // 抑制FindBugs警告，允许使用非恒定SQL字符串执行
  @Override // 重写父类方法，创建不可导入的测试表
  protected void createNonImportableTable(String namespace, String table) throws Exception { // 在指定命名空间下创建一个包含不被ScalarDB支持的数据类型的表，用于测试错误处理
    String nonImportableDataType; // 用于存储不被ScalarDB支持的数据类型名称
    if (JdbcTestUtils.isMysql(rdbEngine)) { // 判断当前数据库引擎是否为MySQL
      nonImportableDataType = "YEAR"; // 设置为YEAR类型，MySQL的年份类型，ScalarDB不支持
    } else if (JdbcTestUtils.isPostgresql(rdbEngine)) { // 判断当前数据库引擎是否为PostgreSQL
      nonImportableDataType = "INTERVAL"; // 设置为INTERVAL类型，PostgreSQL的时间间隔类型，ScalarDB不支持
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 判断当前数据库引擎是否为Oracle
      nonImportableDataType = "INT"; // 设置为INT类型，Oracle的整数类型，用于测试类型映射限制
    } else if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 判断当前数据库引擎是否为SQL Server
      nonImportableDataType = "MONEY"; // 设置为MONEY类型，SQL Server的货币类型，ScalarDB不支持
    } else if (JdbcTestUtils.isDb2(rdbEngine)) { // 判断当前数据库引擎是否为DB2
      nonImportableDataType = "XML"; // 设置为XML类型，DB2的XML数据类型，ScalarDB不支持
    } else { // 不支持的数据库类型
      throw new AssertionError(); // 抛出断言错误，表示遇到了未处理的数据库类型
    }
    testUtils.execute( // 执行SQL语句创建表
        "CREATE TABLE " // SQL建表语句开始
            + rdbEngine.encloseFullTableName(namespace, table) // 添加完整表名
            + "(" // 开始列定义
            + rdbEngine.enclose("pk") // 主键列名
            + " CHAR(8) NOT NULL," // 主键列类型为CHAR(8)且不允许为空
            + rdbEngine.enclose("col") // 列名
            + " " // 列名和类型之间的空格
            + nonImportableDataType // 使用不被支持的数据类型
            + ", PRIMARY KEY(" // 定义主键约束
            + rdbEngine.enclose("pk") // 指定pk列为主键
            + "))"); // 结束列定义和建表语句
  }

  @Override // 重写父类方法，删除不可导入的测试表
  protected void dropNonImportableTable(String namespace, String table) throws Exception { // 删除指定命名空间下的不可导入表，清理测试环境
    testUtils.dropTable(namespace, table); // 调用测试工具类的dropTable方法删除表
  }

  @AfterAll // JUnit 5注解，表示在所有测试方法执行完毕后执行此方法
  @Override // 重写父类的afterAll方法
  public void afterAll() { // 测试类级别的清理方法，用于释放资源
    try { // 捕获可能的异常
      super.afterAll(); // 调用父类的清理方法，执行基类的清理逻辑
    } catch (Exception e) { // 捕获异常
      logger.warn("Failed to call super.afterAll", e); // 记录警告日志，表示调用父类afterAll失败
    }

    try { // 捕获可能的异常
      if (testUtils != null) { // 检查testUtils是否已初始化
        testUtils.close(); // 关闭测试工具类，释放数据库连接等资源
      }
    } catch (Exception e) { // 捕获异常
      logger.warn("Failed to close test utils", e); // 记录警告日志，表示关闭测试工具类失败
    }
  }

  @SuppressWarnings("unused") // 抑制未使用参数的警告，此方法被@DisabledIf注解使用
  private static boolean isSqliteOrOracle() { // 静态方法，用于判断当前测试环境是否为SQLite或Oracle
    return JdbcEnv.isSqlite() || JdbcEnv.isOracle(); // 返回是否为SQLite或Oracle数据库环境
  }

  @Override // 重写父类方法，等待不同会话的DDL操作完成
  protected void waitForDifferentSessionDdl() { // 在某些数据库中，DDL操作可能需要时间在不同会话间同步，此方法用于等待同步完成
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 判断当前数据库引擎是否为YugabyteDB
      // This is needed to avoid schema or catalog version mismatch database errors. // 这是为了避免模式或目录版本不匹配的数据库错误
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 不可中断地休眠1000毫秒，等待YugabyteDB的DDL同步
      return; // 直接返回，不调用父类方法
    }
    super.waitForDifferentSessionDdl(); // 对于非YugabyteDB数据库，调用父类的等待方法
  }
} // 类定义结束

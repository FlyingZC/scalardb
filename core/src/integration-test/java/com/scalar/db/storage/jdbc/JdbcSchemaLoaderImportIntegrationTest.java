package com.scalar.db.storage.jdbc; // JDBC存储模块的包声明，包含JDBC相关的Schema加载器集成测试

import com.google.common.collect.ImmutableMap; // 导入Google Guava的不可变Map工具类，用于创建不可修改的映射
import com.google.common.util.concurrent.Uninterruptibles; // 导入Google Guava的并发工具类，提供不可中断的睡眠方法
import com.scalar.db.api.TableMetadata; // 导入ScalarDB的表元数据API接口，描述表的结构信息
import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的数据库配置类，封装数据库连接配置
import com.scalar.db.io.DataType; // 导入ScalarDB的数据类型枚举，定义支持的数据类型
import com.scalar.db.schemaloader.SchemaLoaderImportIntegrationTestBase; // 导入Schema加载器导入集成测试的基类
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings; // 导入FindBugs注解，用于抑制特定的静态分析警告
import java.util.Map; // 导入Java标准Map接口
import java.util.Properties; // 导入Java标准Properties类，用于配置属性管理
import java.util.concurrent.TimeUnit; // 导入Java并发工具类，提供时间单位枚举
import org.junit.jupiter.api.AfterAll; // 导入JUnit 5的AfterAll注解，标记在所有测试方法执行后运行的方法
import org.junit.jupiter.api.condition.DisabledIf; // 导入JUnit 5的条件禁用注解，基于条件禁用测试
import org.slf4j.Logger; // 导入SLF4J日志接口
import org.slf4j.LoggerFactory; // 导入SLF4J日志工厂类，用于创建Logger实例

@DisabledIf("isSqlite") // 如果是SQLite数据库则禁用该测试类，因为SQLite不支持某些导入功能
public class JdbcSchemaLoaderImportIntegrationTest extends SchemaLoaderImportIntegrationTestBase { // JDBC Schema加载器导入集成测试类，继承自基类，测试从现有JDBC数据库表导入Schema的功能

  private static final Logger logger = // 创建SLF4J日志记录器实例，用于记录测试执行过程中的信息和警告
      LoggerFactory.getLogger(JdbcSchemaLoaderImportIntegrationTest.class); // 获取当前类的Logger实例

  private JdbcAdminImportTestUtils testUtils; // JDBC导入测试工具类实例，提供执行SQL和管理测试表的方法
  private RdbEngineStrategy rdbEngine; // 关系数据库引擎策略实例，用于适配不同数据库的方言和特性

  @Override // 重写基类方法，提供测试配置属性
  protected Properties getProperties(String testName) { // 获取测试属性配置，参数testName用于标识测试名称
    Properties properties = JdbcEnv.getProperties(testName); // 从JDBC环境获取测试配置属性
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 创建JDBC配置对象，封装数据库连接配置
    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建数据库引擎策略，用于适配不同数据库
    testUtils = new JdbcAdminImportTestUtils(properties); // 初始化JDBC导入测试工具类
    return properties; // 返回配置属性对象
  }

  @SuppressFBWarnings("SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE") // 抑制FindBugs警告，因为SQL语句需要根据数据库动态构建
  @Override // 重写基类方法，创建可导入的测试表
  protected void createImportableTable(String namespace, String table) throws Exception { // 创建可导入的测试表，参数namespace为命名空间，table为表名
    String sql; // 声明SQL语句字符串变量

    if (JdbcTestUtils.isMysql(rdbEngine)) { // 如果是MySQL数据库
      sql = // 构建MySQL特定的CREATE TABLE语句
          "CREATE TABLE " // SQL创建表语句开头
              + rdbEngine.encloseFullTableName(namespace, table) // 添加完整表名，包含命名空间和表名，并处理引号
              + "(" // 开始定义列
              + rdbEngine.enclose("pk") // 主键列名，处理引号适配数据库
              + " CHAR(8)," // 定义主键列为CHAR(8)类型
              + rdbEngine.enclose("col1") // 第一列名
              + " CHAR(8)," // 定义col1列为CHAR(8)类型
              + rdbEngine.enclose("col2") // 第二列名
              + " DATETIME," // 定义col2列为DATETIME类型，用于测试类型映射
              + "PRIMARY KEY(" // 开始定义主键约束
              + rdbEngine.enclose("pk") // 指定pk列为主键
              + "))"; // 结束主键定义和表定义
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果是Oracle数据库
      sql = // 构建Oracle特定的CREATE TABLE语句
          "CREATE TABLE " // SQL创建表语句开头
              + rdbEngine.encloseFullTableName(namespace, table) // 添加完整表名
              + "(" // 开始定义列
              + rdbEngine.enclose("pk") // 主键列名
              + " CHAR(8)," // 定义主键列为CHAR(8)类型
              + rdbEngine.enclose("col1") // 第一列名
              + " CHAR(8)," // 定义col1列为CHAR(8)类型
              + rdbEngine.enclose("col2") // 第二列名
              + " DATE," // 定义col2列为DATE类型，Oracle使用DATE而非DATETIME
              + "PRIMARY KEY(" // 开始定义主键约束
              + rdbEngine.enclose("pk") // 指定pk列为主键
              + "))"; // 结束主键定义和表定义
    } else if (JdbcTestUtils.isPostgresql(rdbEngine) || JdbcTestUtils.isSqlServer(rdbEngine)) { // 如果是PostgreSQL或SQL Server数据库
      sql = // 构建PostgreSQL/SQL Server特定的CREATE TABLE语句
          "CREATE TABLE " // SQL创建表语句开头
              + rdbEngine.encloseFullTableName(namespace, table) // 添加完整表名
              + "(" // 开始定义列
              + rdbEngine.enclose("pk") // 主键列名
              + " CHAR(8)," // 定义主键列为CHAR(8)类型
              + rdbEngine.enclose("col1") // 第一列名
              + " CHAR(8)," // 定义col1列为CHAR(8)类型
              + "PRIMARY KEY(" // 开始定义主键约束
              + rdbEngine.enclose("pk") // 指定pk列为主键
              + "))"; // 结束主键定义和表定义
    } else if (JdbcTestUtils.isDb2(rdbEngine)) { // 如果是DB2数据库
      sql = // 构建DB2特定的CREATE TABLE语句
          "CREATE TABLE " // SQL创建表语句开头
              + rdbEngine.encloseFullTableName(namespace, table) // 添加完整表名
              + "(" // 开始定义列
              + rdbEngine.enclose("pk") // 主键列名
              + " CHAR(8) NOT NULL," // 定义主键列为CHAR(8)类型且不为空
              + rdbEngine.enclose("col1") // 第一列名
              + " CHAR(8)," // 定义col1列为CHAR(8)类型
              + rdbEngine.enclose("col2") // 第二列名
              + " TIMESTAMP," // 定义col2列为TIMESTAMP类型
              + "PRIMARY KEY(" // 开始定义主键约束
              + rdbEngine.enclose("pk") // 指定pk列为主键
              + "))"; // 结束主键定义和表定义
    } else { // 如果是其他不支持的数据库
      throw new AssertionError(); // 抛出断言错误，表示不支持的数据库类型
    }

    testUtils.execute(sql); // 通过测试工具执行创建表的SQL语句
  }

  @Override // 重写基类方法，获取导入表的列类型覆盖映射
  protected Map<String, DataType> getImportableTableOverrideColumnsType() { // 返回列名到ScalarDB数据类型的映射，用于覆盖默认的类型映射
    // col1 type override confirms overriding with the default data type mapping does not fail
    // col1类型覆盖确认使用默认数据类型映射进行覆盖不会失败
    // col2 really performs a type override
    // col2真正执行类型覆盖
    if (JdbcTestUtils.isMysql(rdbEngine)) { // 如果是MySQL数据库
      return ImmutableMap.of("col1", DataType.TEXT, "col2", DataType.TIMESTAMPTZ); // 返回不可变映射，col1映射为TEXT类型，col2映射为带时区的时间戳类型
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果是Oracle数据库
      return ImmutableMap.of("col1", DataType.TEXT, "col2", DataType.TIMESTAMP); // 返回不可变映射，col1映射为TEXT类型，col2映射为时间戳类型
    } else if (JdbcTestUtils.isPostgresql(rdbEngine) || JdbcTestUtils.isSqlServer(rdbEngine)) { // 如果是PostgreSQL或SQL Server数据库
      return ImmutableMap.of("col1", DataType.TEXT); // 返回不可变映射，只覆盖col1为TEXT类型
    } else if (JdbcTestUtils.isDb2(rdbEngine)) { // 如果是DB2数据库
      return ImmutableMap.of("col1", DataType.TEXT, "col2", DataType.TIMESTAMPTZ); // 返回不可变映射，col1映射为TEXT类型，col2映射为带时区的时间戳类型
    } else { // 如果是其他不支持的数据库
      throw new AssertionError(); // 抛出断言错误，表示不支持的数据库类型
    }
  }

  @Override // 重写基类方法，获取导入表的元数据
  protected TableMetadata getImportableTableMetadata(boolean hasTypeOverride) { // 获取导入表的元数据，参数hasTypeOverride指示是否应用类型覆盖
    TableMetadata.Builder metadata = TableMetadata.newBuilder(); // 创建表元数据构建器实例
    metadata.addPartitionKey("pk"); // 添加分区键pk到元数据
    metadata.addColumn("pk", DataType.TEXT); // 添加pk列，类型为TEXT
    metadata.addColumn("col1", DataType.TEXT); // 添加col1列，类型为TEXT

    if (JdbcTestUtils.isMysql(rdbEngine)) { // 如果是MySQL数据库
      return metadata // 返回构建的元数据
          .addColumn("col2", hasTypeOverride ? DataType.TIMESTAMPTZ : DataType.TIMESTAMP) // 添加col2列，根据是否类型覆盖选择带时区或不带时区的时间戳类型
          .build(); // 构建最终的TableMetadata对象
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果是Oracle数据库
      return metadata // 返回构建的元数据
          .addColumn("col2", hasTypeOverride ? DataType.TIMESTAMP : DataType.DATE) // 添加col2列，根据是否类型覆盖选择时间戳或日期类型
          .build(); // 构建最终的TableMetadata对象
    } else if (JdbcTestUtils.isPostgresql(rdbEngine) || JdbcTestUtils.isSqlServer(rdbEngine)) { // 如果是PostgreSQL或SQL Server数据库
      return metadata.build(); // 直接返回构建的元数据，没有col2列
    } else if (JdbcTestUtils.isDb2(rdbEngine)) { // 如果是DB2数据库
      return metadata // 返回构建的元数据
          .addColumn("col2", hasTypeOverride ? DataType.TIMESTAMPTZ : DataType.TIMESTAMP) // 添加col2列，根据是否类型覆盖选择带时区或不带时区的时间戳类型
          .build(); // 构建最终的TableMetadata对象
    } else { // 如果是其他不支持的数据库
      throw new AssertionError(); // 抛出断言错误，表示不支持的数据库类型
    }
  }

  @SuppressFBWarnings("SQL_NONCONSTANT_STRING_PASSED_TO_EXECUTE") // 抑制FindBugs警告，因为SQL语句需要根据数据库动态构建
  @Override // 重写基类方法，创建不可导入的测试表
  protected void createNonImportableTable(String namespace, String table) throws Exception { // 创建包含不支持数据类型的测试表，用于测试导入失败场景
    String nonImportableDataType; // 声明不可导入数据类型的字符串变量
    if (JdbcTestUtils.isMysql(rdbEngine)) { // 如果是MySQL数据库
      nonImportableDataType = "YEAR"; // MySQL的YEAR类型不被ScalarDB支持
    } else if (JdbcTestUtils.isPostgresql(rdbEngine)) { // 如果是PostgreSQL数据库
      nonImportableDataType = "INTERVAL"; // PostgreSQL的INTERVAL类型不被ScalarDB支持
    } else if (JdbcTestUtils.isOracle(rdbEngine)) { // 如果是Oracle数据库
      nonImportableDataType = "INT"; // Oracle的INT类型用于测试（虽然可能支持，但用于测试场景）
    } else if (JdbcTestUtils.isSqlServer(rdbEngine)) { // 如果是SQL Server数据库
      nonImportableDataType = "MONEY"; // SQL Server的MONEY类型不被ScalarDB支持
    } else if (JdbcTestUtils.isDb2(rdbEngine)) { // 如果是DB2数据库
      nonImportableDataType = "XML"; // DB2的XML类型不被ScalarDB支持
    } else { // 如果是其他不支持的数据库
      throw new AssertionError(); // 抛出断言错误，表示不支持的数据库类型
    }
    testUtils.execute( // 通过测试工具执行创建表的SQL语句
        "CREATE TABLE " // SQL创建表语句开头
            + rdbEngine.encloseFullTableName(namespace, table) // 添加完整表名
            + "(" // 开始定义列
            + rdbEngine.enclose("pk") // 主键列名
            + " CHAR(8) NOT NULL," // 定义主键列为CHAR(8)类型且不为空
            + rdbEngine.enclose("col") // 列名
            + " " // 空格分隔
            + nonImportableDataType // 使用不可导入的数据类型
            + ", PRIMARY KEY(" // 开始定义主键约束
            + rdbEngine.enclose("pk") // 指定pk列为主键
            + "))"); // 结束主键定义和表定义
  }

  @Override // 重写基类方法，删除不可导入的测试表
  protected void dropNonImportableTable(String namespace, String table) throws Exception { // 删除测试表，参数namespace为命名空间，table为表名
    testUtils.dropTable(namespace, table); // 通过测试工具删除指定的表
  }

  @AfterAll // 标记在所有测试方法执行后运行
  @Override // 重写基类方法
  public void afterAll() { // 测试后的清理方法，释放资源
    try { // 捕获异常以防止清理失败影响测试
      super.afterAll(); // 调用父类的afterAll方法执行基类的清理逻辑
    } catch (Exception e) { // 捕获清理过程中的异常
      logger.warn("Failed to call super.afterAll", e); // 记录警告日志，说明父类清理失败
    }

    try { // 捕获异常以防止资源释放失败影响测试
      if (testUtils != null) { // 检查测试工具实例是否已初始化
        testUtils.close(); // 关闭测试工具，释放数据库连接等资源
      }
    } catch (Exception e) { // 捕获资源释放过程中的异常
      logger.warn("Failed to close test utils", e); // 记录警告日志，说明测试工具关闭失败
    }
  }

  @SuppressWarnings("unused") // 抑制未使用参数的警告，因为该方法被注解引用
  private static boolean isSqlite() { // 静态方法，检查当前环境是否为SQLite
    return JdbcEnv.isSqlite(); // 调用JdbcEnv的静态方法判断是否为SQLite数据库
  }

  @Override // 重写基类方法，等待不同会话的DDL操作完成
  protected void waitForDifferentSessionDdl() { // 等待DDL操作在不同会话中生效，处理某些数据库的延迟可见性问题
    if (JdbcTestUtils.isYugabyte(rdbEngine)) { // 如果是YugabyteDB数据库
      // This is needed to avoid schema or catalog version mismatch database errors.
      // 这是必要的，以避免schema或catalog版本不匹配的数据库错误
      Uninterruptibles.sleepUninterruptibly(1000, TimeUnit.MILLISECONDS); // 不可中断地睡眠1000毫秒，等待DDL操作生效
      return; // 直接返回，不调用父类方法
    }
    super.waitForDifferentSessionDdl(); // 对于其他数据库，调用父类的默认等待逻辑
  }
}
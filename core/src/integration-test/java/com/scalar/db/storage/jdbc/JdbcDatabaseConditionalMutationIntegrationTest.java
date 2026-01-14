package com.scalar.db.storage.jdbc; // JDBC数据库存储包路径

import com.scalar.db.api.DistributedStorageConditionalMutationIntegrationTestBase; // 导入分布式存储条件变更集成测试基类
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.io.Column; // 导入列数据结构类
import com.scalar.db.io.DataType; // 导入数据类型枚举类
import com.scalar.db.util.TestUtils; // 导入测试工具类
import java.util.Properties; // 导入Java属性类
import java.util.Random; // 导入随机数生成类

public class JdbcDatabaseConditionalMutationIntegrationTest // JDBC数据库条件变更集成测试类，用于测试JDBC存储引擎的条件更新功能
    extends DistributedStorageConditionalMutationIntegrationTestBase { // 继承分布式存储条件变更集成测试基类，复用测试逻辑

  private RdbEngineStrategy rdbEngine; // 关系型数据库引擎策略实例，用于适配不同数据库（MySQL、Oracle等）的特性差异

  @Override // 重写父类方法，提供测试所需的数据库属性配置
  protected Properties getProperties(String testName) { // 根据测试名称获取数据库连接属性
    Properties properties = JdbcEnv.getProperties(testName); // 从JDBC环境配置中获取测试属性
    JdbcConfig config = new JdbcConfig(new DatabaseConfig(properties)); // 使用数据库属性创建JDBC配置对象
    rdbEngine = RdbEngineFactory.create(config); // 根据配置创建具体的数据库引擎策略（MySQL、Oracle等）
    return properties; // 返回获取到的数据库属性配置
  }

  @Override // 重写父类方法，根据数据库引擎特性调整并发线程数
  protected int getThreadNum() { // 获取测试使用的并发线程数
    if (JdbcTestUtils.isMysql(rdbEngine)) { // 检查当前数据库引擎是否为MySQL
      // Since Deadlock error sometimes happens in MySQL, change the concurrency to 1 // 由于MySQL在高并发下可能出现死锁错误，因此将并发数降为1
      return 1; // 返回单线程配置以避免死锁
    }
    return super.getThreadNum(); // 对于非MySQL数据库，使用父类的默认线程数配置
  }

  @Override // 重写父类方法，根据数据库引擎特性生成随机列值
  protected Column<?> getColumnWithRandomValue( // 生成具有随机值的列对象
      Random random, String columnName, DataType dataType) { // 参数：随机数生成器、列名、数据类型
    if (JdbcTestUtils.isOracle(rdbEngine)) { // 检查当前数据库引擎是否为Oracle
      if (dataType == DataType.DOUBLE) { // 检查数据类型是否为双精度浮点数
        return JdbcTestUtils.getRandomOracleDoubleColumn(random, columnName); // Oracle对DOUBLE类型有特殊处理，使用专门的随机值生成方法
      }
      // don't allow empty value since Oracle treats empty value as NULL // 不允许空值，因为Oracle会将空字符串视为NULL
      return TestUtils.getColumnWithRandomValue(random, columnName, dataType, false); // 生成不允许为空的随机列值
    }
    return super.getColumnWithRandomValue(random, columnName, dataType); // 对于非Oracle数据库，使用父类的默认随机值生成逻辑
  }

  @Override // 重写父类方法，检查数据库是否支持对BLOB列进行条件操作
  protected boolean isConditionOnBlobColumnSupported() { // 判断是否支持对BLOB类型列进行条件查询/更新
    return !JdbcTestUtils.isOracle(rdbEngine); // Oracle不支持对BLOB列进行条件操作，因此返回非Oracle数据库的判断结果
  }
}
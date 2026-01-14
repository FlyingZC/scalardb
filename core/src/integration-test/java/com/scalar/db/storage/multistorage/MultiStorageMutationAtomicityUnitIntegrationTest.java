package com.scalar.db.storage.multistorage; // 多存储相关测试的包声明

import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态方法，用于测试断言

import com.scalar.db.api.DistributedStorageMutationAtomicityUnitIntegrationTestBase; // 导入分布式存储变更原子性单元集成测试基类
import com.scalar.db.api.Put; // 导入Put操作类，用于插入或更新数据
import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类
import com.scalar.db.exception.storage.ExecutionException; // 导入存储执行异常类
import com.scalar.db.io.Key; // 导入Key类，用于定义主键
import java.util.Arrays; // 导入Arrays工具类，用于数组操作
import java.util.Properties; // 导入Properties类，用于配置属性管理
import org.assertj.core.api.Assertions; // 导入AssertJ的Assertions类，用于异常捕获
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法

public class MultiStorageMutationAtomicityUnitIntegrationTest // 测试多存储环境下的变更原子性单元行为，确保跨存储操作时的原子性约束得到正确执行
    extends DistributedStorageMutationAtomicityUnitIntegrationTestBase { // 继承分布式存储变更原子性单元集成测试基类，复用基础测试逻辑

  @Override // 重写父类方法，提供多存储环境的配置属性
  public Properties getProperties(String testName) { // 获取测试用的配置属性，testName参数用于区分不同测试的配置
    Properties properties = new Properties(); // 创建新的Properties对象用于存储配置
    properties.setProperty(DatabaseConfig.STORAGE, "multi-storage"); // 设置存储类型为多存储模式

    // Define storages, jdbc and cassandra // 定义存储类型，使用JDBC和Cassandra两种存储后端
    properties.setProperty(MultiStorageConfig.STORAGES, "jdbc,cassandra"); // 配置多存储的存储列表，包含jdbc和cassandra

    Properties propertiesForJdbc = MultiStorageEnv.getPropertiesForJdbc(testName); // 获取JDBC存储的配置属性，传入测试名称以生成唯一配置
    for (String propertyName : propertiesForJdbc.stringPropertyNames()) { // 遍历JDBC配置的所有属性名
      properties.setProperty( // 将JDBC配置属性设置到主配置中
          MultiStorageConfig.STORAGES // 使用存储配置前缀
              + ".jdbc." // 添加jdbc存储标识符
              + propertyName.substring(DatabaseConfig.PREFIX.length()), // 去除属性名中的scalar.db前缀
          propertiesForJdbc.getProperty(propertyName)); // 设置属性值
    }

    Properties propertiesForCassandra = MultiStorageEnv.getPropertiesForCassandra(testName); // 获取Cassandra存储的配置属性，传入测试名称以生成唯一配置
    for (String propertyName : propertiesForCassandra.stringPropertyNames()) { // 遍历Cassandra配置的所有属性名
      properties.setProperty( // 将Cassandra配置属性设置到主配置中
          MultiStorageConfig.STORAGES // 使用存储配置前缀
              + ".cassandra." // 添加cassandra存储标识符
              + propertyName.substring(DatabaseConfig.PREFIX.length()), // 去除属性名中的scalar.db前缀
          propertiesForCassandra.getProperty(propertyName)); // 设置属性值
    }

    // Define namespace mappings // 定义命名空间映射，将逻辑命名空间映射到具体的物理存储
    properties.setProperty( // 设置命名空间映射配置
        MultiStorageConfig.NAMESPACE_MAPPING, // 使用命名空间映射配置键
        NAMESPACE1 + ":jdbc," + NAMESPACE2 + ":jdbc," + NAMESPACE3 + ":cassandra"); // 将NAMESPACE1和NAMESPACE2映射到jdbc存储，NAMESPACE3映射到cassandra存储

    // The default storage is jdbc // 设置默认存储为jdbc
    properties.setProperty(MultiStorageConfig.DEFAULT_STORAGE, "jdbc"); // 配置默认存储后端为jdbc，当命名空间未明确映射时使用

    // Add testName as a metadata schema suffix // 将测试名称作为元数据架构后缀，避免不同测试间的元数据冲突
    properties.setProperty( // 设置系统命名空间名称
        DatabaseConfig.SYSTEM_NAMESPACE_NAME, // 使用系统命名空间配置键
        DatabaseConfig.DEFAULT_SYSTEM_NAMESPACE_NAME + "_" + testName); // 在默认系统命名空间后添加测试名称后缀

    // Metadata cache expiration time // 设置元数据缓存过期时间
    properties.setProperty(DatabaseConfig.METADATA_CACHE_EXPIRATION_TIME_SECS, "1"); // 配置元数据缓存过期时间为1秒，确保测试时元数据能够及时更新

    return properties; // 返回完整的配置属性对象
  }

  @Test // 标注为JUnit测试方法
  public void mutate_MutationsAcrossStorageGiven_ShouldBehaveCorrectlyBaseOnMutationAtomicityUnit() // 测试当给定跨存储的变更操作时，系统应基于变更原子性单元正确处理行为
      throws ExecutionException { // 声明可能抛出执行异常
    // Arrange // 准备测试数据
    Put put1 = // 创建第一个Put操作对象，用于向namespace1的TABLE1表插入数据
        Put.newBuilder() // 使用Put构建器创建Put对象
            .namespace(namespace1) // 设置命名空间为namespace1（映射到jdbc存储）
            .table(TABLE1) // 设置表名为TABLE1
            .partitionKey(Key.ofInt(COL_NAME1, 0)) // 设置分区键，使用COL_NAME1列，值为0
            .clusteringKey(Key.ofInt(COL_NAME2, 1)) // 设置聚类键，使用COL_NAME2列，值为1
            .intValue(COL_NAME3, 1) // 设置整型列COL_NAME3的值为1
            .build(); // 构建Put对象
    Put put2 = // 创建第二个Put操作对象，用于向namespace3的TABLE1表插入数据
        Put.newBuilder() // 使用Put构建器创建Put对象
            .namespace(namespace3) // 设置命名空间为namespace3（映射到cassandra存储）
            .table(TABLE1) // 设置表名为TABLE1
            .partitionKey(Key.ofInt(COL_NAME1, 1)) // 设置分区键，使用COL_NAME1列，值为1
            .clusteringKey(Key.ofInt(COL_NAME2, 2)) // 设置聚类键，使用COL_NAME2列，值为2
            .intValue(COL_NAME3, 2) // 设置整型列COL_NAME3的值为2
            .build(); // 构建Put对象

    // Act // 执行测试操作
    Exception exception = // 捕获执行异常
        Assertions.catchException(() -> storage.mutate(Arrays.asList(put1, put2))); // 尝试执行跨存储的批量变更操作，put1在jdbc存储，put2在cassandra存储

    // Assert // 验证测试结果
    assertThat(exception).isInstanceOf(IllegalArgumentException.class); // 断言抛出的异常类型为IllegalArgumentException，因为跨存储操作违反了变更原子性单元约束
  } // 测试方法结束
} // 测试类结束
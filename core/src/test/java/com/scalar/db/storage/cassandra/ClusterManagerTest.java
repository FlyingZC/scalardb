package com.scalar.db.storage.cassandra; // 定义ClusterManagerTest类的包路径，属于cassandra存储模块的测试包

import static com.datastax.driver.core.Metadata.quote; // 导入Cassandra元数据工具类的静态引用方法，用于引用保留关键字
import static org.assertj.core.api.Assertions.assertThat; // 导入AssertJ断言库的静态引用方法，用于断言测试结果
import static org.assertj.core.api.Assertions.assertThatThrownBy; // 导入AssertJ断言库的静态引用方法，用于断言抛出的异常
import static org.mockito.ArgumentMatchers.anyString; // 导入Mockito参数匹配器的静态引用方法，用于匹配任意字符串参数
import static org.mockito.Mockito.mock; // 导入Mockito的mock静态方法，用于创建模拟对象
import static org.mockito.Mockito.when; // 导入Mockito的when静态方法，用于设置模拟对象的行为

import com.datastax.driver.core.Cluster; // 导入Cassandra集群核心类，代表Cassandra集群连接
import com.datastax.driver.core.KeyspaceMetadata; // 导入Cassandra键空间元数据类，包含键空间的元信息
import com.datastax.driver.core.Metadata; // 导入Cassandra元数据类，包含集群的元信息
import com.datastax.driver.core.Session; // 导入Cassandra会话类，用于执行CQL语句
import com.datastax.driver.core.TableMetadata; // 导入Cassandra表元数据类，包含表的元信息
import com.datastax.driver.core.exceptions.NoHostAvailableException; // 导入Cassandra不可用主机异常类，当没有可用主机时抛出
import org.junit.jupiter.api.BeforeEach; // 导入JUnit5的BeforeEach注解，用于在每个测试方法执行前运行
import org.junit.jupiter.api.Test; // 导入JUnit5的Test注解，用于标记测试方法
import org.mockito.Mock; // 导入Mockito的Mock注解，用于创建模拟对象字段
import org.mockito.Mockito; // 导入Mockito核心类，用于创建和管理模拟对象
import org.mockito.MockitoAnnotations; // 导入Mockito注解初始化类，用于初始化Mock注解

public class ClusterManagerTest { // ClusterManagerTest类，用于测试ClusterManager类的功能，验证Cassandra集群管理器的元数据获取逻辑
  private static final String ANY_KEYSPACE_NAME = "any_keyspace"; // 定义测试用的任意键空间名称常量，用于测试参数
  private static final String ANY_TABLE_NAME = "any_table"; // 定义测试用的任意表名称常量，用于测试参数
  @Mock private Cluster cluster; // 使用Mock注解创建Cluster模拟对象，代表Cassandra集群连接的模拟
  @Mock private Session session; // 使用Mock注解创建Session模拟对象，代表Cassandra会话的模拟
  private ClusterManager manager; // 声明ClusterManager实例变量，用于测试的被测对象

  @BeforeEach // JUnit5注解，标记此方法在每个测试方法执行前运行
  public void setUp() throws Exception { // setUp方法，用于初始化测试环境，抛出Exception以处理可能的初始化异常
    MockitoAnnotations.openMocks(this).close(); // 初始化Mock注解标注的字段，并立即关闭AutoCloseable资源

    // Arrange // 测试准备阶段注释，表示准备测试数据和模拟对象
    manager = Mockito.spy(new ClusterManager(cluster, session)); // 使用Mockito.spy创建ClusterManager的间谍对象，可以监控真实方法的调用
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void constructor_NullGiven_ShouldThrowNullPointerException() { // 测试方法，验证构造函数传入null参数时是否抛出NullPointerException
    // Act Assert // 测试执行和断言阶段注释，表示执行被测代码并验证结果
    assertThatThrownBy(() -> new ClusterManager(null)).isInstanceOf(NullPointerException.class); // 断言当传入null参数时，构造函数抛出NullPointerException异常
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void getMetadata_ExistingKeyspaceAndTableGiven_ShouldReturnMetadata() { // 测试方法，验证当键空间和表都存在时，getMetadata方法返回正确的元数据
    // Arrange // 测试准备阶段注释，表示准备测试数据和模拟对象
    Metadata metadata = mock(Metadata.class); // 创建Metadata模拟对象，代表Cassandra集群的元数据
    KeyspaceMetadata keyspaceMetadata = mock(KeyspaceMetadata.class); // 创建KeyspaceMetadata模拟对象，代表键空间的元数据
    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建TableMetadata模拟对象，代表表的元数据
    when(cluster.getMetadata()).thenReturn(metadata); // 设置cluster.getMetadata()方法调用时返回metadata模拟对象
    when(metadata.getKeyspace(anyString())).thenReturn(keyspaceMetadata); // 设置metadata.getKeyspace()方法调用时返回keyspaceMetadata模拟对象
    when(keyspaceMetadata.getTable(anyString())).thenReturn(tableMetadata); // 设置keyspaceMetadata.getTable()方法调用时返回tableMetadata模拟对象

    // Act // 测试执行阶段注释，表示执行被测方法
    TableMetadata actual = manager.getMetadata(ANY_KEYSPACE_NAME, ANY_TABLE_NAME); // 调用manager.getMetadata()方法获取表元数据，传入测试用的键空间名和表名

    // Assert // 测试断言阶段注释，表示验证测试结果
    assertThat(actual).isEqualTo(tableMetadata); // 断言实际返回的元数据对象等于预期的tableMetadata模拟对象
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void getMetadata_WithReservedKeywordsExistingKeyspaceAndTableGiven_ShouldReturnMetadata() { // 测试方法，验证当键空间和表名使用保留关键字时，getMetadata方法能正确处理并返回元数据
    // Arrange // 测试准备阶段注释，表示准备测试数据和模拟对象
    String keyspace = "keyspace"; // 定义使用保留关键字"keyspace"作为键空间名
    String table = "table"; // 定义使用保留关键字"table"作为表名

    Metadata metadata = mock(Metadata.class); // 创建Metadata模拟对象，代表Cassandra集群的元数据
    KeyspaceMetadata keyspaceMetadata = mock(KeyspaceMetadata.class); // 创建KeyspaceMetadata模拟对象，代表键空间的元数据
    TableMetadata tableMetadata = mock(TableMetadata.class); // 创建TableMetadata模拟对象，代表表的元数据
    when(cluster.getMetadata()).thenReturn(metadata); // 设置cluster.getMetadata()方法调用时返回metadata模拟对象
    when(metadata.getKeyspace(quote(keyspace))).thenReturn(keyspaceMetadata); // 设置metadata.getKeyspace()方法调用时返回keyspaceMetadata模拟对象，使用quote方法引用保留关键字
    when(keyspaceMetadata.getTable(quote(table))).thenReturn(tableMetadata); // 设置keyspaceMetadata.getTable()方法调用时返回tableMetadata模拟对象，使用quote方法引用保留关键字

    // Act // 测试执行阶段注释，表示执行被测方法
    TableMetadata actual = manager.getMetadata(keyspace, table); // 调用manager.getMetadata()方法获取表元数据，传入使用保留关键字的键空间名和表名

    // Assert // 测试断言阶段注释，表示验证测试结果
    assertThat(actual).isEqualTo(tableMetadata); // 断言实际返回的元数据对象等于预期的tableMetadata模拟对象
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void getMetadata_NoHostAvailable_ShouldThrowNoHostAvailableException() { // 测试方法，验证当没有可用主机时，getMetadata方法抛出NoHostAvailableException异常
    // Arrange // 测试准备阶段注释，表示准备测试数据和模拟对象
    when(cluster.getMetadata()).thenThrow(NoHostAvailableException.class); // 设置cluster.getMetadata()方法调用时抛出NoHostAvailableException异常

    // Act Assert // 测试执行和断言阶段注释，表示执行被测代码并验证结果
    assertThatThrownBy(() -> manager.getMetadata(ANY_KEYSPACE_NAME, ANY_TABLE_NAME)) // 断言当调用manager.getMetadata()方法时抛出异常
        .isInstanceOf(NoHostAvailableException.class); // 验证抛出的异常是NoHostAvailableException类型
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void getMetadata_KeyspaceNotExists_ShouldReturnNull() { // 测试方法，验证当键空间不存在时，getMetadata方法返回null
    // Arrange // 测试准备阶段注释，表示准备测试数据和模拟对象
    Metadata metadata = mock(Metadata.class); // 创建Metadata模拟对象，代表Cassandra集群的元数据
    when(cluster.getMetadata()).thenReturn(metadata); // 设置cluster.getMetadata()方法调用时返回metadata模拟对象
    when(metadata.getKeyspace(anyString())).thenReturn(null); // 设置metadata.getKeyspace()方法调用时返回null，模拟键空间不存在

    // Act // 测试执行阶段注释，表示执行被测方法
    TableMetadata actual = manager.getMetadata(ANY_KEYSPACE_NAME, ANY_TABLE_NAME); // 调用manager.getMetadata()方法获取表元数据，传入测试用的键空间名和表名

    // Assert // 测试断言阶段注释，表示验证测试结果
    assertThat(actual).isNull(); // 断言实际返回的元数据对象为null
  }

  @Test // JUnit5注解，标记此方法为测试方法
  public void getMetadata_TableNotExists_ShouldReturnNull() { // 测试方法，验证当表不存在时，getMetadata方法返回null
    // Arrange // 测试准备阶段注释，表示准备测试数据和模拟对象
    Metadata metadata = mock(Metadata.class); // 创建Metadata模拟对象，代表Cassandra集群的元数据
    KeyspaceMetadata keyspaceMetadata = mock(KeyspaceMetadata.class); // 创建KeyspaceMetadata模拟对象，代表键空间的元数据
    when(cluster.getMetadata()).thenReturn(metadata); // 设置cluster.getMetadata()方法调用时返回metadata模拟对象
    when(metadata.getKeyspace(anyString())).thenReturn(keyspaceMetadata); // 设置metadata.getKeyspace()方法调用时返回keyspaceMetadata模拟对象
    when(keyspaceMetadata.getTable(anyString())).thenReturn(null); // 设置keyspaceMetadata.getTable()方法调用时返回null，模拟表不存在

    // Act // 测试执行阶段注释，表示执行被测方法
    TableMetadata actual = manager.getMetadata(ANY_KEYSPACE_NAME, ANY_TABLE_NAME); // 调用manager.getMetadata()方法获取表元数据，传入测试用的键空间名和表名

    // Assert // 测试断言阶段注释，表示验证测试结果
    assertThat(actual).isNull(); // 断言实际返回的元数据对象为null
  }
} // 类结束花括号，ClusterManagerTest类定义结束

package com.scalar.db.storage.cassandra;

import com.scalar.db.transaction.singlecrudoperation.SingleCrudOperationTransactionIntegrationTestBase;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;

public class SingleCrudOperationTransactionIntegrationTestWithCassandra // 单次CRUD操作事务的Cassandra集成测试类，继承自抽象基类，用于在Cassandra存储后端上验证单次CRUD操作事务的功能特性，采用模板方法模式提供Cassandra特定的配置实现
    extends SingleCrudOperationTransactionIntegrationTestBase {

  @Override
  protected Properties getProps(String testName) { // 获取Cassandra数据库连接属性，参数testName用于生成唯一的系统命名空间后缀以隔离不同测试的元数据，返回包含连接点、用户名、密码等配置的Properties对象
    return CassandraEnv.getProperties(testName); // 调用CassandraEnv工具类的静态方法获取管理员权限的数据库配置，包含Cassandra连接点、认证信息和元数据缓存设置
  }

  @Override
  protected Map<String, String> getCreationOptions() { // 获取表创建选项，返回用于配置Cassandra表创建时的参数映射，主要用于设置复制因子等键空间级别属性
    return Collections.singletonMap(CassandraAdmin.REPLICATION_FACTOR, "1"); // 创建不可修改的单元素Map，设置Cassandra表的复制因子为1，表示数据只在集群中保存一个副本，适用于单节点测试环境以提高测试效率
  }

  @Override
  protected boolean isTimestampTypeSupported() { // 检查是否支持时间戳数据类型，Cassandra存储后端在此测试中不支持时间戳类型，需要告知基类跳过相关测试用例
    return false; // 返回false表示Cassandra存储后端不支持时间戳类型，基类将禁用所有涉及时间戳类型的测试用例
  }
}

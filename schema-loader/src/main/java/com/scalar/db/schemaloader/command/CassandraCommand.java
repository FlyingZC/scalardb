package com.scalar.db.schemaloader.command; // Cassandra命令类所在的包，用于处理Cassandra特定的schema加载命令

import com.scalar.db.config.DatabaseConfig; // 导入数据库配置类，用于设置连接参数
import com.scalar.db.schemaloader.SchemaLoaderException; // 导入Schema加载异常类，用于处理加载过程中的错误
import com.scalar.db.storage.cassandra.CassandraAdmin; // 导入Cassandra管理类，提供Cassandra特定的管理功能
import com.scalar.db.storage.cassandra.CassandraAdmin.CompactionStrategy; // 导入Cassandra压缩策略枚举，定义数据压缩方式
import com.scalar.db.storage.cassandra.CassandraAdmin.ReplicationStrategy; // 导入Cassandra复制策略枚举，定义数据复制方式
import java.util.HashMap; // 导入HashMap类，用于存储键值对配置选项
import java.util.Map; // 导入Map接口，用于定义配置选项的集合类型
import java.util.Properties; // 导入Properties类，用于存储数据库连接属性
import java.util.concurrent.Callable; // 导入Callable接口，使该命令可以作为任务被调用执行
import picocli.CommandLine.ArgGroup; // 导入picocli的参数组注解，用于组织相关命令行参数
import picocli.CommandLine.Command; // 导入picocli的命令注解，用于标记该类为命令行命令
import picocli.CommandLine.Option; // 导入picocli的选项注解，用于定义命令行参数选项

@Command( // 使用picocli的Command注解定义该类为命令行命令
    name = "java -jar scalardb-schema-loader-<version>.jar --cassandra", // 命令名称，展示如何运行该命令
    description = "Create/Delete Cassandra schemas") // 命令描述，说明该命令用于创建或删除Cassandra的schema
public class CassandraCommand extends StorageSpecificCommand implements Callable<Integer> { // Cassandra命令类，继承自存储特定命令基类，并实现Callable接口以支持异步调用

  @Option( // 使用Option注解定义命令行参数选项
      names = {"-h", "--host"}, // 定义参数名称，支持短选项-h和长选项--host
      description = "Cassandra host IP") // 参数描述，说明该参数用于指定Cassandra服务器的主机IP地址
  private String hostIp; // 私有成员变量，存储Cassandra服务器的主机IP地址

  @Option( // 使用Option注解定义命令行参数选项
      names = {"-P", "--port"}, // 定义参数名称，支持短选项-P和长选项--port
      description = "Cassandra Port") // 参数描述，说明该参数用于指定Cassandra服务器的端口号
  private String port; // 私有成员变量，存储Cassandra服务器的端口号

  @Option( // 使用Option注解定义命令行参数选项
      names = {"-u", "--user"}, // 定义参数名称，支持短选项-u和长选项--user
      description = "Cassandra user", // 参数描述，说明该参数用于指定Cassandra的用户名
      required = true) // 标记该参数为必填项
  private String user; // 私有成员变量，存储Cassandra的用户名

  @Option( // 使用Option注解定义命令行参数选项
      names = {"-p", "--password"}, // 定义参数名称，支持短选项-p和长选项--password
      description = "Cassandra password", // 参数描述，说明该参数用于指定Cassandra的密码
      required = true) // 标记该参数为必填项
  private String password; // 私有成员变量，存储Cassandra的密码

  @Option( // 使用Option注解定义命令行参数选项
      names = {"-n", "--network-strategy"}, // 定义参数名称，支持短选项-n和长选项--network-strategy
      description = "Cassandra network strategy, must be SimpleStrategy or NetworkTopologyStrategy") // 参数描述，说明该参数用于指定Cassandra的网络复制策略，必须是SimpleStrategy或NetworkTopologyStrategy之一
  private ReplicationStrategy replicationStrategy; // 私有成员变量，存储Cassandra的数据复制策略枚举值

  @Option( // 使用Option注解定义命令行参数选项
      names = {"-c", "--compaction-strategy"}, // 定义参数名称，支持短选项-c和长选项--compaction-strategy
      description = "Cassandra compaction strategy, must be LCS, STCS or TWCS") // 参数描述，说明该参数用于指定Cassandra的数据压缩策略，必须是LCS、STCS或TWCS之一
  private CompactionStrategy compactionStrategy; // 私有成员变量，存储Cassandra的数据压缩策略枚举值

  @Option( // 使用Option注解定义命令行参数选项
      names = {"-R", "--replication-factor"}, // 定义参数名称，支持短选项-R和长选项--replication-factor
      description = "Cassandra replication factor") // 参数描述，说明该参数用于指定Cassandra的数据复制因子
  private String replicationFactor; // 私有成员变量，存储Cassandra的数据复制因子字符串

  @ArgGroup private Mode mode; // 使用ArgGroup注解将模式相关参数组合在一起，私有成员变量存储操作模式（创建或删除）

  @Override // 重写父类方法，实现Callable接口的call方法
  public Integer call() throws SchemaLoaderException { // 命令的执行方法，返回整数表示执行结果，可能抛出Schema加载异常
    Properties props = new Properties(); // 创建Properties对象，用于存储数据库连接配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, hostIp); // 设置Cassandra的连接点（主机IP）到配置属性中
    if (port != null) { // 判断端口号是否不为空
      props.setProperty(DatabaseConfig.CONTACT_PORT, port); // 如果端口号不为空，则设置Cassandra的连接端口到配置属性中
    } // 结束if条件判断
    props.setProperty(DatabaseConfig.USERNAME, user); // 设置Cassandra的用户名到配置属性中
    props.setProperty(DatabaseConfig.PASSWORD, password); // 设置Cassandra的密码到配置属性中
    props.setProperty(DatabaseConfig.STORAGE, "cassandra"); // 设置存储类型为cassandra到配置属性中

    Map<String, String> options = new HashMap<>(); // 创建HashMap对象，用于存储Cassandra特定的配置选项
    if (replicationStrategy != null) { // 判断复制策略是否不为空
      options.put(CassandraAdmin.REPLICATION_STRATEGY, replicationStrategy.toString()); // 如果复制策略不为空，则将复制策略添加到配置选项中
    } // 结束if条件判断
    if (compactionStrategy != null) { // 判断压缩策略是否不为空
      options.put(CassandraAdmin.COMPACTION_STRATEGY, compactionStrategy.toString()); // 如果压缩策略不为空，则将压缩策略添加到配置选项中
    } // 结束if条件判断
    if (replicationFactor != null) { // 判断复制因子是否不为空
      options.put(CassandraAdmin.REPLICATION_FACTOR, replicationFactor); // 如果复制因子不为空，则将复制因子添加到配置选项中
    } // 结束if条件判断

    execute(props, options); // 调用父类的execute方法，执行schema加载操作，传入配置属性和Cassandra特定选项
    return 0; // 返回0表示命令执行成功
  } // 结束call方法

  @Override // 重写父类方法
  Mode getMode() { // 获取操作模式的方法，返回当前命令的操作模式
    return mode; // 返回存储的mode成员变量，即操作模式（创建或删除）
  } // 结束getMode方法
} // 结束CassandraCommand类定义
package com.scalar.db.schemaloader.command; // 声明包名，属于SchemaLoader模块的command子包

import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB的数据库配置类，用于构建数据库连接属性
import java.util.Collections; // 导入Java集合工具类，用于创建不可修改的空集合
import java.util.Map; // 导入Map接口，用于存储配置选项
import java.util.Properties; // 导入Properties类，用于存储数据库连接属性
import java.util.concurrent.Callable; // 导入Callable接口，使该类可作为可调用任务执行
import picocli.CommandLine.ArgGroup; // 导入picocli的参数组注解，用于将相关参数分组
import picocli.CommandLine.Command; // 导入picocli的命令注解，用于标记该类为CLI命令
import picocli.CommandLine.Option; // 导入picocli的选项注解，用于标记命令行参数

@Command(
    name = "java -jar scalardb-schema-loader-<version>.jar --jdbc", // 定义命令名称和使用方式
    description = "Create/Delete JDBC schemas") // 命令描述，说明该命令用于创建或删除JDBC数据库模式
public class JdbcCommand extends StorageSpecificCommand implements Callable<Integer> { // JDBC命令类，继承自存储特定命令基类，实现Callable接口使其可执行

  @Option(
      names = {"-j", "--jdbc-url"}, // 定义JDBC URL参数的短选项和长选项名称
      description = "JDBC URL", // 参数描述，说明这是JDBC连接URL
      required = true) // 标记该参数为必填项
  private String url; // JDBC连接URL，用于指定要连接的JDBC数据库地址

  @Option(
      names = {"-u", "--user"}, // 定义用户名参数的短选项和长选项名称
      description = "JDBC user", // 参数描述，说明这是JDBC用户名
      required = true) // 标记该参数为必填项
  private String user; // JDBC用户名，用于数据库身份验证

  @Option(
      names = {"-p", "--password"}, // 定义密码参数的短选项和长选项名称
      description = "JDBC password", // 参数描述，说明这是JDBC密码
      required = true) // 标记该参数为必填项
  private String password; // JDBC密码，与用户名配合用于数据库身份验证

  @ArgGroup private Mode mode; // 模式参数组，包含创建或删除模式的操作类型

  @Override
  public Integer call() throws Exception { // 实现Callable接口的call方法，作为命令执行的入口点
    Properties props = new Properties(); // 创建Properties对象，用于存储数据库配置属性
    props.setProperty(DatabaseConfig.CONTACT_POINTS, url); // 将JDBC URL设置为连接点属性
    props.setProperty(DatabaseConfig.USERNAME, user); // 将用户名设置为用户名属性
    props.setProperty(DatabaseConfig.PASSWORD, password); // 将密码设置为密码属性
    props.setProperty(DatabaseConfig.STORAGE, "jdbc"); // 将存储类型设置为jdbc，指定使用JDBC存储引擎

    Map<String, String> options = Collections.emptyMap(); // 创建空的不可修改Map，用于存储额外的配置选项

    execute(props, options); // 调用父类的execute方法，执行实际的数据库模式创建或删除操作
    return 0; // 返回0表示命令执行成功
  }

  @Override
  Mode getMode() { // 重写父类的getMode方法，用于获取当前的操作模式
    return mode; // 返回模式参数组，包含创建或删除的具体操作类型
  }
}

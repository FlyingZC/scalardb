package com.scalar.db.schemaloader.command;

import com.scalar.db.config.DatabaseConfig;
import com.scalar.db.schemaloader.SchemaLoaderException;
import com.scalar.db.storage.dynamo.DynamoAdmin;
import com.scalar.db.storage.dynamo.DynamoConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Callable;
import picocli.CommandLine.ArgGroup;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(
    name = "java -jar scalardb-schema-loader-<version>.jar --dynamo",
    description = "Create/Delete DynamoDB schemas")
public class DynamoCommand extends StorageSpecificCommand implements Callable<Integer> { // DynamoDB专用的命令行命令类，继承自StorageSpecificCommand，用于处理DynamoDB的schema创建和删除操作，实现Callable接口以支持命令行调用

  @Option(
      names = {"-u", "--user"},
      description = "AWS access key ID",
      required = true)
  private String awsKeyId; // AWS访问密钥ID，用于身份验证，必填参数

  @Option(
      names = {"-p", "--password"},
      description = "AWS access secret key",
      required = true)
  private String awsSecKey; // AWS访问密钥，用于身份验证，必填参数

  @Option(names = "--region", description = "AWS region", required = true)
  private String awsRegion; // AWS区域，指定DynamoDB服务所在的地理区域，必填参数

  @Option(
      names = {"-r", "--ru"},
      description = "Base resource unit")
  private String ru; // 基础资源单位，用于配置DynamoDB表的读写容量，可选参数

  @Option(names = "--no-scaling", description = "Disable auto-scaling for DynamoDB")
  private Boolean noScaling; // 是否禁用DynamoDB的自动扩展功能，可选参数

  @Option(names = "--no-backup", description = "Disable continuous backup for DynamoDB")
  private Boolean noBackup; // 是否禁用DynamoDB的连续备份功能，可选参数

  @Option(
      names = "--endpoint-override",
      description = "Endpoint with which the DynamoDB SDK should communicate")
  private String endpointOverride; // 覆盖DynamoDB SDK的端点URL，用于连接本地或自定义的DynamoDB服务，可选参数

  @ArgGroup private Mode mode; // 模式参数组，包含创建或删除schema的操作模式

  @Override
  public Integer call() throws SchemaLoaderException { // 命令执行入口方法，构建配置并执行schema操作
    Properties props = new Properties(); // 创建Properties对象用于存储数据库配置信息
    props.setProperty(DatabaseConfig.CONTACT_POINTS, awsRegion); // 设置AWS区域作为连接点
    props.setProperty(DatabaseConfig.USERNAME, awsKeyId); // 设置AWS访问密钥ID作为用户名
    props.setProperty(DatabaseConfig.PASSWORD, awsSecKey); // 设置AWS访问密钥作为密码
    props.setProperty(DatabaseConfig.STORAGE, "dynamo"); // 设置存储类型为dynamo

    if (endpointOverride != null) { // 如果指定了端点覆盖参数
      props.setProperty(DynamoConfig.ENDPOINT_OVERRIDE, endpointOverride); // 设置DynamoDB的端点覆盖配置
    }

    Map<String, String> options = new HashMap<>(); // 创建Map对象用于存储DynamoDB特定的配置选项
    if (ru != null) { // 如果指定了资源单位参数
      options.put(DynamoAdmin.REQUEST_UNIT, ru); // 将资源单位配置添加到选项Map中
    }
    if (noScaling != null) { // 如果指定了是否禁用自动扩展参数
      options.put(DynamoAdmin.NO_SCALING, noScaling.toString()); // 将自动扩展配置添加到选项Map中
    }
    if (noBackup != null) { // 如果指定了是否禁用备份参数
      options.put(DynamoAdmin.NO_BACKUP, noBackup.toString()); // 将备份配置添加到选项Map中
    }

    execute(props, options); // 调用父类的execute方法执行schema创建或删除操作
    return 0; // 返回成功状态码
  }

  @Override
  Mode getMode() { // 获取当前操作模式的方法
    return mode; // 返回模式参数组对象
  }
}

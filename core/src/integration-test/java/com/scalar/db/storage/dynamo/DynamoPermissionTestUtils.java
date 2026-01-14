package com.scalar.db.storage.dynamo; // 定义DynamoDB存储实现的测试工具类所在的包路径

import com.scalar.db.config.DatabaseConfig; // 导入ScalarDB数据库配置类，用于读取数据库连接配置
import com.scalar.db.util.PermissionTestUtils; // 导入权限测试工具接口，定义了权限管理相关的标准方法
import java.util.Optional; // 导入Java Optional类，用于处理可能为null的值，避免空指针异常
import java.util.Properties; // 导入Java Properties类，用于存储键值对形式的配置信息
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials; // 导入AWS基础凭证类，用于存储AWS访问密钥ID和秘密访问密钥
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider; // 导入AWS静态凭证提供者，用于提供固定的AWS凭证
import software.amazon.awssdk.core.exception.SdkException; // 导入AWS SDK异常基类，用于捕获AWS SDK操作过程中的异常
import software.amazon.awssdk.policybuilder.iam.IamEffect; // 导入IAM策略效果枚举，用于定义策略是允许(ALLOW)还是拒绝(DENY)操作
import software.amazon.awssdk.policybuilder.iam.IamPolicy; // 导入IAM策略构建器，用于创建和配置AWS IAM权限策略
import software.amazon.awssdk.policybuilder.iam.IamResource; // 导入IAM资源类，用于定义策略适用的AWS资源范围
import software.amazon.awssdk.regions.Region; // 导入AWS区域类，用于指定AWS服务的地理区域
import software.amazon.awssdk.services.iam.IamClient; // 导入IAM客户端，用于与AWS IAM服务进行交互，管理用户和权限
import software.amazon.awssdk.services.iam.model.AttachUserPolicyRequest; // 导入附加用户策略请求类，用于将策略附加到IAM用户
import software.amazon.awssdk.services.iam.model.AttachedPolicy; // 导入已附加策略模型类，表示已附加到用户的策略信息
import software.amazon.awssdk.services.iam.model.CreatePolicyRequest; // 导入创建策略请求类，用于创建新的IAM策略
import software.amazon.awssdk.services.iam.model.CreatePolicyVersionRequest; // 导入创建策略版本请求类，用于为现有策略创建新版本
import software.amazon.awssdk.services.iam.model.DeletePolicyVersionRequest; // 导入删除策略版本请求类，用于删除策略的非默认版本
import software.amazon.awssdk.services.iam.model.ListAttachedUserPoliciesRequest; // 导入列出用户附加策略请求类，用于查询用户已附加的所有策略
import software.amazon.awssdk.services.iam.model.ListPolicyVersionsRequest; // 导入列出策略版本请求类，用于查询策略的所有版本
import software.amazon.awssdk.services.iam.model.User; // 导入IAM用户模型类，表示AWS IAM用户的信息

public class DynamoPermissionTestUtils implements PermissionTestUtils { // DynamoDB权限测试工具类，实现了权限测试工具接口，负责管理DynamoDB测试环境中的IAM用户权限
  public static final int SLEEP_BETWEEN_TESTS_SECONDS = 10; // 测试之间的休眠时间常量(秒)，用于避免测试之间的资源冲突，确保IAM策略变更生效
  private static final String IAM_POLICY_NAME = "test-dynamodb-permissions"; // IAM策略名称常量，用于标识测试专用的DynamoDB权限策略
  private static final IamPolicy POLICY = // 定义静态IAM策略常量，包含测试所需的DynamoDB和Application Auto Scaling权限
      IamPolicy.builder() // 创建IAM策略构建器实例
          .addStatement( // 添加策略语句到策略中
              s -> // 使用lambda表达式配置策略语句
                  s.effect(IamEffect.ALLOW) // 设置策略效果为允许(ALLOW)，即授予执行操作的权限
                      .addAction("dynamodb:ConditionCheckItem") // 添加DynamoDB条件检查项操作权限，用于条件更新操作
                      .addAction("dynamodb:PutItem") // 添加DynamoDB写入项操作权限，用于插入数据
                      .addAction("dynamodb:ListTables") // 添加DynamoDB列出表操作权限，用于查询表列表
                      .addAction("dynamodb:DeleteItem") // 添加DynamoDB删除项操作权限，用于删除数据
                      .addAction("dynamodb:Scan") // 添加DynamoDB扫描操作权限，用于全表扫描查询
                      .addAction("dynamodb:Query") // 添加DynamoDB查询操作权限，用于基于键的查询
                      .addAction("dynamodb:UpdateItem") // 添加DynamoDB更新项操作权限，用于更新数据
                      .addAction("dynamodb:DeleteTable") // 添加DynamoDB删除表操作权限，用于删除表
                      .addAction("dynamodb:UpdateContinuousBackups") // 添加DynamoDB更新连续备份操作权限，用于配置备份策略
                      .addAction("dynamodb:CreateTable") // 添加DynamoDB创建表操作权限，用于创建新表
                      .addAction("dynamodb:DescribeTable") // 添加DynamoDB描述表操作权限，用于获取表详细信息
                      .addAction("dynamodb:GetItem") // 添加DynamoDB获取项操作权限，用于读取单个数据项
                      .addAction("dynamodb:DescribeContinuousBackups") // 添加DynamoDB描述连续备份操作权限，用于查询备份状态
                      .addAction("dynamodb:UpdateTable") // 添加DynamoDB更新表操作权限，用于修改表配置
                      .addAction("application-autoscaling:RegisterScalableTarget") // 添加Application Auto Scaling注册可扩展目标操作权限，用于启用自动扩缩容
                      .addAction("application-autoscaling:DeleteScalingPolicy") // 添加Application Auto Scaling删除扩缩容策略操作权限，用于移除扩缩容规则
                      .addAction("application-autoscaling:PutScalingPolicy") // 添加Application Auto Scaling设置扩缩容策略操作权限，用于配置扩缩容规则
                      .addAction("application-autoscaling:DeregisterScalableTarget") // 添加Application Auto Scaling注销可扩展目标操作权限，用于禁用自动扩缩容
                      .addAction("application-autoscaling:TagResource") // 添加Application Auto Scaling标记资源操作权限，用于为资源添加标签
                      .addResource(IamResource.ALL)) // 设置策略适用的资源范围为所有资源(IamResource.ALL)，即不限制资源
          .build(); // 构建IAM策略对象
  private final IamClient client; // IAM客户端成员变量，用于与AWS IAM服务交互，管理用户和策略，final修饰保证引用不可变

  public DynamoPermissionTestUtils(Properties properties) { // 构造函数，接收Properties配置对象，初始化DynamoDB权限测试工具
    DynamoConfig config = new DynamoConfig(new DatabaseConfig(properties)); // 使用传入的Properties创建DatabaseConfig，再创建DynamoConfig对象，封装DynamoDB相关配置
    this.client = // 初始化IAM客户端成员变量
        IamClient.builder() // 创建IAM客户端构建器
            .region(Region.of(config.getRegion())) // 设置AWS区域，从DynamoConfig中获取区域配置
            .credentialsProvider( // 设置凭证提供者
                StaticCredentialsProvider.create( // 创建静态凭证提供者
                    AwsBasicCredentials.create( // 创建AWS基础凭证
                        config.getAccessKeyId(), config.getSecretAccessKey()))) // 从DynamoConfig中获取访问密钥ID和秘密访问密钥
            .build(); // 构建IAM客户端实例
  }

  @Override // 标记该方法重写PermissionTestUtils接口的方法
  public void createNormalUser(String userName, String password) { // 创建普通用户方法，接收用户名和密码参数
    // Do nothing for DynamoDB. // DynamoDB使用IAM用户而非数据库用户，因此此方法无需实现任何操作
  }

  @Override // 标记该方法重写PermissionTestUtils接口的方法
  public void dropNormalUser(String userName) { // 删除普通用户方法，接收用户名参数
    // Do nothing for DynamoDB. // DynamoDB使用IAM用户，删除操作由IAM服务管理，因此此方法无需实现任何操作
  }

  @Override // 标记该方法重写PermissionTestUtils接口的方法
  public void grantRequiredPermission(String userName) { // 授予所需权限方法，接收用户名参数，用于为用户分配测试所需的DynamoDB权限
    try { // 开始try块，捕获AWS SDK操作可能抛出的异常
      User user = client.getUser().user(); // 通过IAM客户端获取当前IAM用户信息
      Optional<String> attachedPolicyArn = getAttachedPolicyArn(user.userName()); // 调用辅助方法获取用户已附加的策略ARN，返回Optional包装的结果
      if (attachedPolicyArn.isPresent()) { // 检查用户是否已附加了测试策略
        String policyArn = attachedPolicyArn.get(); // 从Optional中获取策略ARN字符串
        try { // 内层try块，捕获策略更新操作可能抛出的异常
          deleteStalePolicyVersions(policyArn); // 删除策略的所有非默认版本，避免策略版本数量超过限制
          createNewPolicyVersion(policyArn); // 为策略创建新版本，更新策略内容
        } catch (SdkException e) { // 捕获AWS SDK异常
          throw new RuntimeException( // 抛出运行时异常，包装AWS SDK异常
              String.format( // 格式化错误消息
                  "Failed to update policy for user: %s, policyArn: %s", userName, policyArn), // 错误消息包含用户名和策略ARN
              e); // 将原始异常作为原因
        }
      } else { // 用户未附加测试策略的情况
        String policyArn = createNewPolicy(); // 调用辅助方法创建新的IAM策略，返回策略ARN
        try { // 内层try块，捕获策略附加操作可能抛出的异常
          client.attachUserPolicy( // 调用IAM客户端将策略附加到用户
              AttachUserPolicyRequest.builder() // 创建附加用户策略请求构建器
                  .userName(user.userName()) // 设置目标用户名
                  .policyArn(policyArn) // 设置要附加的策略ARN
                  .build()); // 构建请求对象
        } catch (SdkException e) { // 捕获AWS SDK异常
          throw new RuntimeException( // 抛出运行时异常，包装AWS SDK异常
              String.format( // 格式化错误消息
                  "Failed to attach new policy for user: %s, policyArn: %s", userName, policyArn), // 错误消息包含用户名和策略ARN
              e); // 将原始异常作为原因
        }
      }
    } catch (SdkException e) { // 捕获外层AWS SDK异常
      throw new RuntimeException( // 抛出运行时异常，包装AWS SDK异常
          String.format( // 格式化错误消息
              "Failed to grant required permissions for user: %s, error: %s", // 错误消息模板
              userName, e.getMessage()), // 填充用户名和异常消息
          e); // 将原始异常作为原因
    }
  }

  @Override // 标记该方法重写PermissionTestUtils接口的方法
  public void close() { // 关闭资源方法，用于释放IAM客户端连接
    client.close(); // 关闭IAM客户端，释放底层HTTP连接资源
  }

  private Optional<String> getAttachedPolicyArn(String userName) { // 获取用户已附加策略ARN的私有方法，接收用户名参数，返回Optional包装的策略ARN
    AttachedPolicy attachedPolicy = // 声明已附加策略变量
        client // 使用IAM客户端
            .listAttachedUserPolicies( // 调用列出用户附加策略方法
                ListAttachedUserPoliciesRequest.builder().userName(userName).build()) // 构建请求，指定用户名
            .attachedPolicies().stream() // 获取策略列表并转换为流，支持链式操作
            .filter(policy -> policy.policyName().equals(DynamoPermissionTestUtils.IAM_POLICY_NAME)) // 过滤策略，只保留名称匹配测试策略名称的策略
            .findFirst() // 获取第一个匹配的策略，如果没有匹配则返回空Optional
            .orElse(null); // 如果没有找到匹配策略，返回null
    return Optional.ofNullable(attachedPolicy).map(AttachedPolicy::policyArn); // 将attachedPolicy转换为Optional，如果非null则提取其policyArn属性
  }

  private String createNewPolicy() { // 创建新策略的私有方法，返回新创建的策略ARN
    return client // 使用IAM客户端
        .createPolicy( // 调用创建策略方法
            CreatePolicyRequest.builder() // 创建策略请求构建器
                .policyName(IAM_POLICY_NAME) // 设置策略名称为测试策略名称常量
                .policyDocument(POLICY.toJson()) // 设置策略文档为预定义策略的JSON格式
                .build()) // 构建请求对象
        .policy() // 获取创建的策略对象
        .arn(); // 提取策略的ARN(Amazon资源名称)
  }

  private void deleteStalePolicyVersions(String policyArn) { // 删除过期策略版本的私有方法，接收策略ARN参数，用于清理策略的非默认版本
    client.listPolicyVersions(ListPolicyVersionsRequest.builder().policyArn(policyArn).build()) // 列出指定策略的所有版本
        .versions().stream() // 获取版本列表并转换为流，支持链式操作
        .filter(version -> !version.isDefaultVersion()) // 过滤版本，只保留非默认版本
        .forEach( // 对每个非默认版本执行删除操作
            version -> // lambda表达式处理每个策略版本
                client.deletePolicyVersion( // 调用删除策略版本方法
                    DeletePolicyVersionRequest.builder() // 创建删除策略版本请求构建器
                        .policyArn(policyArn) // 设置要删除版本的策略ARN
                        .versionId(version.versionId()) // 设置要删除的版本ID
                        .build())); // 构建请求对象
  }

  private void createNewPolicyVersion(String policyArn) { // 创建新策略版本的私有方法，接收策略ARN参数，用于更新策略内容
    client.createPolicyVersion( // 调用创建策略版本方法
        CreatePolicyVersionRequest.builder() // 创建策略版本请求构建器
            .policyArn(policyArn) // 设置要创建版本的目标策略ARN
            .policyDocument(POLICY.toJson()) // 设置新版本的策略文档为预定义策略的JSON格式
            .setAsDefault(true) // 将新版本设置为默认版本，使其立即生效
            .build()); // 构建请求对象
  }
} // 类结束标记

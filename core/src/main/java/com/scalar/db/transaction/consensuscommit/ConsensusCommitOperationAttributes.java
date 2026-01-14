package com.scalar.db.transaction.consensuscommit;

import com.scalar.db.api.Put;
import java.util.Map;
import java.util.Optional;

/** A utility class to manipulate the operation attributes for Consensus Commit. */ // 一个工具类，用于操作 Consensus Commit 协议的操作属性
public final class ConsensusCommitOperationAttributes { // 工具类，用于管理 Consensus Commit 事务的操作属性，提供启用/禁用隐式预读和插入模式的静态方法

  private static final String OPERATION_ATTRIBUTE_PREFIX = "cc-"; // 操作属性名称的前缀，所有 Consensus Commit 相关的属性都以 "cc-" 开头以便于识别和管理
  public static final String IMPLICIT_PRE_READ_ENABLED = // 隐式预读启用标志的属性键，用于标识是否在 Put 操作前自动执行预读操作
      OPERATION_ATTRIBUTE_PREFIX + "implicit-pre-read-enabled"; // 拼接前缀和属性名，生成完整的属性键名 "cc-implicit-pre-read-enabled"
  public static final String INSERT_MODE_ENABLED = // 插入模式启用标志的属性键，用于标识 Put 操作是否以插入模式执行
      OPERATION_ATTRIBUTE_PREFIX + "insert-mode-enabled"; // 拼接前缀和属性名，生成完整的属性键名 "cc-insert-mode-enabled"

  private ConsensusCommitOperationAttributes() {} // 私有构造函数，防止实例化，因为这是一个纯工具类，所有方法都是静态的

  public static Put enableImplicitPreRead(Put put) { // 启用隐式预读功能，为 Put 操作添加隐式预读属性，返回带有属性的新 Put 对象
    return Put.newBuilder(put).attribute(IMPLICIT_PRE_READ_ENABLED, "true").build(); // 使用 Put 的构建器模式，基于原 Put 对象创建新对象并添加隐式预读属性
  }

  public static void enableImplicitPreRead(Map<String, String> attributes) { // 启用隐式预读功能，在属性映射中添加隐式预读标志
    attributes.put(IMPLICIT_PRE_READ_ENABLED, "true"); // 将隐式预读属性键和值 "true" 放入属性映射中
  }

  public static Put disableImplicitPreRead(Put put) { // 禁用隐式预读功能，从 Put 操作中移除隐式预读属性，返回移除属性后的新 Put 对象
    return Put.newBuilder(put).clearAttribute(IMPLICIT_PRE_READ_ENABLED).build(); // 使用 Put 的构建器模式，基于原 Put 对象创建新对象并清除隐式预读属性
  }

  public static void disableImplicitPreRead(Map<String, String> attributes) { // 禁用隐式预读功能，从属性映射中移除隐式预读标志
    attributes.remove(IMPLICIT_PRE_READ_ENABLED); // 从属性映射中移除隐式预读属性键
  }

  public static Put enableInsertMode(Put put) { // 启用插入模式，为 Put 操作添加插入模式属性，返回带有属性的新 Put 对象
    return Put.newBuilder(put).attribute(INSERT_MODE_ENABLED, "true").build(); // 使用 Put 的构建器模式，基于原 Put 对象创建新对象并添加插入模式属性
  }

  public static void enableInsertMode(Map<String, String> attributes) { // 启用插入模式，在属性映射中添加插入模式标志
    attributes.put(INSERT_MODE_ENABLED, "true"); // 将插入模式属性键和值 "true" 放入属性映射中
  }

  public static Put disableInsertMode(Put put) { // 禁用插入模式，从 Put 操作中移除插入模式属性，返回移除属性后的新 Put 对象
    return Put.newBuilder(put).clearAttribute(INSERT_MODE_ENABLED).build(); // 使用 Put 的构建器模式，基于原 Put 对象创建新对象并清除插入模式属性
  }

  public static void disableInsertMode(Map<String, String> attributes) { // 禁用插入模式，从属性映射中移除插入模式标志
    attributes.remove(INSERT_MODE_ENABLED); // 从属性映射中移除插入模式属性键
  }

  public static boolean isImplicitPreReadEnabled(Put put) { // 检查 Put 操作是否启用了隐式预读功能，返回布尔值表示是否启用
    Optional<String> attribute = put.getAttribute(IMPLICIT_PRE_READ_ENABLED); // 从 Put 对象中获取隐式预读属性的 Optional 包装值
    return attribute.isPresent() && "true".equalsIgnoreCase(attribute.get()); // 判断属性是否存在且值为 "true"（不区分大小写），返回检查结果
  }

  public static boolean isInsertModeEnabled(Put put) { // 检查 Put 操作是否启用了插入模式，返回布尔值表示是否启用
    Optional<String> attribute = put.getAttribute(INSERT_MODE_ENABLED); // 从 Put 对象中获取插入模式属性的 Optional 包装值
    return attribute.isPresent() && "true".equalsIgnoreCase(attribute.get()); // 判断属性是否存在且值为 "true"（不区分大小写），返回检查结果
  }
}

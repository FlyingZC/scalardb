package com.scalar.db.common.error;

import java.util.Objects;

public interface ScalarDbError { // ScalarDB 错误接口，定义了所有 ScalarDB 错误类型必须实现的基础契约，用于统一错误处理和错误信息构建

  String getComponentName(); // 获取错误所属的组件名称，用于标识错误来源（如 storage、transaction 等模块）

  Category getCategory(); // 获取错误分类，用于对错误进行分类管理（如 VALIDATION、EXECUTION 等）

  String getId(); // 获取错误唯一标识符，长度必须为 4 个字符，用于在组件内唯一标识该错误

  String getMessage(); // 获取错误描述消息模板，可以包含格式化占位符，用于向用户展示错误原因

  String getCause(); // 获取错误原因说明，解释导致该错误的根本原因

  String getSolution(); // 获取错误解决方案，指导用户如何修复或规避该错误

  // This method validates the error. It is called in the constructor of the enum to ensure that the
  // error is valid.
  default void validate( // 验证错误对象的完整性，在枚举构造函数中调用，确保错误定义符合规范
      String componentName, // 组件名称参数，不能为空
      Category category, // 错误分类参数，不能为空
      String id, // 错误 ID 参数，不能为空且长度必须为 4
      String message, // 错误消息模板参数，不能为空
      String cause, // 错误原因参数，不能为空
      String solution) { // 解决方案参数，不能为空
    Objects.requireNonNull(componentName, "The component name must not be null."); // 验证组件名称不为空，否则抛出 NullPointerException
    Objects.requireNonNull(category, "The category must not be null."); // 验证错误分类不为空，否则抛出 NullPointerException

    Objects.requireNonNull(id, "The id must not be null."); // 验证错误 ID 不为空，否则抛出 NullPointerException
    if (id.length() != 4) { // 检查错误 ID 长度是否为 4 个字符
      throw new IllegalArgumentException("The length of the id must be 4"); // 如果长度不为 4，抛出 IllegalArgumentException
    }

    Objects.requireNonNull(message, "The message must not be null."); // 验证错误消息不为空，否则抛出 NullPointerException
    Objects.requireNonNull(cause, "The cause must not be null."); // 验证错误原因不为空，否则抛出 NullPointerException
    Objects.requireNonNull(solution, "The solution must not be null."); // 验证解决方案不为空，否则抛出 NullPointerException
  }

  /**
   * Builds the error code. The code is built as follows:
   *
   * <p>{@code <componentName>-<categoryId><id>}
   *
   * @return the built code
   */
  default String buildCode() { // 构建完整的错误代码，格式为：组件名-分类ID+错误ID（如 STORAGE-V0001）
    return getComponentName() + "-" + getCategory().getId() + getId(); // 拼接组件名、分类 ID 和错误 ID 形成完整错误码
  }

  /**
   * Builds the error message with the given arguments. The message is built as follows:
   *
   * <p>{@code <componentName>-<categoryId><id>: <message>}
   *
   * @param args the arguments to be formatted into the message
   * @return the formatted message
   */
  default String buildMessage(Object... args) { // 构建格式化后的完整错误消息，包含错误码和格式化后的错误描述
    return buildCode() // 先构建错误代码
        + ": " // 添加冒号分隔符
        + (args.length == 0 ? getMessage() : String.format(getMessage(), args)); // 如果没有参数则直接返回消息模板，否则使用参数格式化消息
  }
}

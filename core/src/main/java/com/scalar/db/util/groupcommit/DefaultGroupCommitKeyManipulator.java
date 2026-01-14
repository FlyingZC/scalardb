package com.scalar.db.util.groupcommit; // 包声明，定义该类所属的包路径，位于scalardb的groupcommit工具包中

import java.util.concurrent.ThreadLocalRandom; // 导入ThreadLocalRandom类，用于生成线程安全的随机数

public class DefaultGroupCommitKeyManipulator // 默认的GroupCommit键操作器实现类，负责生成和操作group commit中的各种键（父键、子键、完整键等），实现GroupCommitKeyManipulator接口，基于字符串类型的键进行操作
    implements GroupCommitKeyManipulator<String, String, String, String, String> { // 实现GroupCommitKeyManipulator接口，定义了5个泛型类型参数，分别代表：ParentKey（父键）、ChildKey（子键）、FullKey（完整键）、EmittedFullKey（发出的完整键）、EmittedParentKey（发出的父键），这里都使用String类型
  private static final int PRIMARY_KEY_SIZE = 24; // 定义父键（主键）的固定长度为24个字符，这是group commit中父键的标准长度
  private static final char DELIMITER = '$'; // 定义父键和子键之间的分隔符为'$'字符，用于在完整键中区分父键和子键
  private static final int MAX_FULL_KEY_SIZE = 64; // 定义完整键的最大长度为64个字符，这是整个group commit键系统的最大长度限制
  private static final int MAX_CHILD_KEY_SIZE = // 计算子键的最大长度，通过完整键最大长度减去父键长度和分隔符长度得出
      MAX_FULL_KEY_SIZE - PRIMARY_KEY_SIZE - 1 /* delimiter */; // 完整键最大长度64 - 父键长度24 - 分隔符长度1 = 子键最大长度39
  private static final char[] CHARS_FOR_PRIMARY_KEY; // 声明用于生成父键的字符数组，包含数字、大写字母和小写字母
  private static final int CHARS_FOR_PRIMARY_KEY_SIZE; // 声明用于生成父键的字符数组长度

  static { // 静态初始化块，用于初始化CHARS_FOR_PRIMARY_KEY字符数组
    int digitsLen = '9' - '0' + 1; // 计算数字字符的数量（0-9共10个）
    int upperCasesLen = 'Z' - 'A' + 1; // 计算大写字母的数量（A-Z共26个）
    int lowerCasesLen = 'z' - 'a' + 1; // 计算小写字母的数量（a-z共26个）
    CHARS_FOR_PRIMARY_KEY = new char[digitsLen + upperCasesLen + lowerCasesLen]; // 创建字符数组，大小为数字+大写字母+小写字母的总数（10+26+26=62）

    int index = 0; // 初始化索引为0，用于向字符数组中填充字符
    for (char c = '0'; c <= '9'; c++) { // 遍历所有数字字符（0-9）
      CHARS_FOR_PRIMARY_KEY[index++] = c; // 将当前数字字符添加到字符数组中，并递增索引
    }
    for (char c = 'A'; c <= 'Z'; c++) { // 遍历所有大写字母（A-Z）
      CHARS_FOR_PRIMARY_KEY[index++] = c; // 将当前大写字母添加到字符数组中，并递增索引
    }
    for (char c = 'a'; c <= 'z'; c++) { // 遍历所有小写字母（a-z）
      CHARS_FOR_PRIMARY_KEY[index++] = c; // 将当前小写字母添加到字符数组中，并递增索引
    }

    CHARS_FOR_PRIMARY_KEY_SIZE = CHARS_FOR_PRIMARY_KEY.length; // 保存字符数组的长度（62），用于后续随机选择字符时的范围限制
  }

  @Override // 重写接口方法，表示这是从GroupCommitKeyManipulator接口继承的方法
  public String generateParentKey() { // 生成一个新的父键（主键），返回一个24字符的随机字符串
    char[] chars = new char[PRIMARY_KEY_SIZE]; // 创建一个字符数组，长度为父键的标准长度（24）
    for (int i = 0; i < PRIMARY_KEY_SIZE; i++) { // 循环24次，为每个位置生成一个随机字符
      chars[i] = // 将随机选择的字符赋值给当前数组位置
          CHARS_FOR_PRIMARY_KEY[ThreadLocalRandom.current().nextInt(CHARS_FOR_PRIMARY_KEY_SIZE)]; // 使用线程安全的随机数生成器从字符数组中随机选择一个字符（0-61之间的索引）
    }
    return new String(chars); // 将字符数组转换为字符串并返回，作为生成的父键
  }

  @Override // 重写接口方法，表示这是从GroupCommitKeyManipulator接口继承的方法
  public String fullKey(String parentKey, String childKey) { // 根据父键和子键构建完整键，格式为"parentKey$childKey"
    if (parentKey.length() != PRIMARY_KEY_SIZE) { // 验证父键长度是否符合标准（必须是24个字符）
      throw new IllegalArgumentException( // 如果父键长度不正确，抛出非法参数异常
          String.format( // 格式化错误消息
              "The length of parent key must be %d. ParentKey: %s", PRIMARY_KEY_SIZE, childKey)); // 错误消息指出父键长度必须是24，并显示实际的父键值
    }
    if (childKey.length() > MAX_CHILD_KEY_SIZE) { // 验证子键长度是否超过最大限制（不能超过39个字符）
      throw new IllegalArgumentException( // 如果子键长度超过限制，抛出非法参数异常
          String.format( // 格式化错误消息
              "The length of child key must not exceed %d. ChildKey: %s", // 错误消息模板
              MAX_CHILD_KEY_SIZE, childKey)); // 错误消息指出子键长度不能超过39，并显示实际的子键值
    }
    return parentKey + DELIMITER + childKey; // 返回拼接后的完整键，格式为"parentKey$childKey"
  }

  @Override // 重写接口方法，表示这是从GroupCommitKeyManipulator接口继承的方法
  public boolean isFullKey(Object obj) { // 判断给定的对象是否是一个有效的完整键
    if (!(obj instanceof String)) { // 首先检查对象是否为String类型
      return false; // 如果不是String类型，则不是完整键，返回false
    }
    String key = (String) obj; // 将对象强制转换为String类型
    return key.length() > PRIMARY_KEY_SIZE && key.charAt(PRIMARY_KEY_SIZE) == DELIMITER; // 判断是否为完整键：长度必须大于24（父键长度），且第24个字符（索引24）必须是分隔符'$'
  }

  @Override // 重写接口方法，表示这是从GroupCommitKeyManipulator接口继承的方法
  public Keys<String, String, String> keysFromFullKey(String fullKey) { // 从完整键中解析出父键、子键和完整键本身，返回一个Keys对象
    if (!isFullKey(fullKey)) { // 首先验证输入的fullKey是否是一个有效的完整键
      throw new IllegalArgumentException("Invalid full key. Key:" + fullKey); // 如果不是有效的完整键，抛出非法参数异常，显示无效的键值
    }

    return new Keys<>( // 创建并返回一个新的Keys对象，包含解析出的三个键
        fullKey.substring(0, PRIMARY_KEY_SIZE), // 从完整键中提取父键部分（前24个字符）
        fullKey.substring(PRIMARY_KEY_SIZE + 1 /* delimiter */), // 从完整键中提取子键部分（从第25个字符开始到末尾，跳过分隔符）
        fullKey); // 完整键本身
  }

  @Override // 重写接口方法，表示这是从GroupCommitKeyManipulator接口继承的方法
  public String emitFullKeyFromFullKey(String fullKey) { // 将完整键转换为发出的完整键，由于这里使用的是String类型，直接返回原值
    // Return the string as is since the value is already String. // 因为值已经是String类型，直接返回字符串本身
    return fullKey; // 返回输入的完整键，不做任何转换
  }

  @Override // 重写接口方法，表示这是从GroupCommitKeyManipulator接口继承的方法
  public String emitParentKeyFromParentKey(String parentKey) { // 将父键转换为发出的父键，由于这里使用的是String类型，直接返回原值
    // Return the string as is since the value is already String. // 因为值已经是String类型，直接返回字符串本身
    return parentKey; // 返回输入的父键，不做任何转换
  }
}
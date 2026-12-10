/* ============================================================
   云枢智学 · 原型 Mock 数据
   （纯前端原型数据，不代表真实业务数据）
   ============================================================ */
(function (global) {
  'use strict';

  /* ---------- 工具 ---------- */
  function hash(str) {
    let h = 2166136261;
    for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 16777619); }
    return Math.abs(h);
  }
  const pick = (arr, seed) => arr[seed % arr.length];

  /* ---------- 题目原始定义 ---------- */
  const RAW = {
    'ai-agent': {
      name: 'AI应用与智能体开发', icon: '🤖', color: '#6366f1', tag: 'Agent · RAG · 提示词',
      desc: '从提示词工程到多智能体协作，掌握 AI 应用落地的完整链路。',
      stages: [
        {
          id: 'st1', name: '智能体基础', icon: '🧩', qs: [
            { t: 'single', d: '中等', s: '在基于 LLM 的智能体架构中，负责决定下一步调用哪个工具的核心组件是？', o: ['记忆模块', '规划模块', '感知模块', '安全护栏'], a: [1], e: '规划（Planning）模块负责拆解任务、决定行动顺序与工具调用；记忆模块负责信息存取，感知负责输入理解，安全护栏负责约束边界。', tags: ['智能体架构', '工具调用'] },
            { t: 'multiple', d: '简单', s: '以下哪些属于 ReAct 智能体范式的关键要素？', o: ['推理（Reasoning）', '行动（Acting）', '观察（Observation）', '模型全量微调'], a: [0, 1, 2], e: 'ReAct 通过「推理 → 行动 → 观察」循环驱动智能体，无需每次都做全量微调。', tags: ['ReAct', '范式'] },
            { t: 'judge', d: '简单', s: '智能体中的长期记忆通常使用向量数据库存储语义化内容。', a: [0], e: '长期记忆常将对话、文档等转成向量存入向量库，再按语义相似度召回。', tags: ['记忆', '向量数据库'] },
            { t: 'short', d: '中等', s: '请简述 ReAct 范式中「推理—行动—观察」循环的工作过程。', a: [], at: '模型先基于用户目标与历史观察进行推理，明确当前应完成的子任务；随后选择一个工具并生成调用参数执行行动；工具返回结果作为新的观察进入上下文；模型再次推理，判断任务是否完成，若未完成则继续循环，直至得出最终答案或达到最大步数。', e: '关注三个环节的闭环，以及上下文如何累积观察结果。', tags: ['ReAct', '流程'] }
          ]
        },
        {
          id: 'st2', name: 'RAG 与知识库', icon: '📚', qs: [
            { t: 'single', d: '中等', s: 'RAG 流程中，文档切分（Chunking）的主要目的是？', o: ['降低模型参数量', '让检索片段适配上下文窗口', '提升模型训练速度', '对文档进行加密'], a: [1], e: '切分把长文档变成语义相对完整的片段，既能提升召回精度，也能控制送入上下文窗口的 token 数量。', tags: ['RAG', 'Chunking'] },
            { t: 'multiple', d: '困难', s: '以下哪些措施可以缓解 RAG 的召回噪声？', o: ['无脑增大 Top-K 且不过滤', '引入重排序（Rerank）', '混合检索（向量 + 关键词）', '按元数据做过滤'], a: [1, 2, 3], e: '重排序、混合检索与元数据过滤都能提升进入生成阶段的片段质量；单纯增大 Top-K 可能引入更多噪声。', tags: ['RAG', '召回优化'] },
            { t: 'judge', d: '中等', s: '在 RAG 中，只要向量库返回了相似片段，就一定能生成准确答案。', a: [1], e: '相似不等于正确。片段可能过时、不完整或与问题无关，还需要重排序、可信度校验与拒答策略。', tags: ['RAG', '可靠性'] },
            { t: 'short', d: '困难', s: '设计一个企业知识库问答的 RAG 方案，说明召回与生成两个阶段的关键优化点。', a: [], at: '召回阶段：按文档结构做语义切分并保留标题路径；对 query 做改写与意图识别；向量 + BM25 混合检索并做 Rerank；按部门、权限、时效做元数据过滤。生成阶段：限定只能依据检索片段作答，要求引用出处；对低置信度问题拒答或转人工；设置缓存与反馈闭环，持续回流 badcase 优化知识库与提示词。', e: '分别从召回质量、生成可控性两个维度展开，并补充评测闭环。', tags: ['RAG', '方案设计'] }
          ]
        }
      ]
    },

    'llm': {
      name: 'AI大模型开发', icon: '🧠', color: '#8b5cf6', tag: 'Transformer · 微调 · 推理',
      desc: '理解大模型底层原理，掌握微调、对齐与推理优化的工程方法。',
      stages: [
        {
          id: 'st1', name: '大模型基础', icon: '🔬', qs: [
            { t: 'single', d: '简单', s: 'Transformer 中自注意力机制的核心作用是？', o: ['建立序列内任意位置的依赖关系', '降低词表大小', '替代激活函数', '压缩模型参数'], a: [0], e: '自注意力让每个 token 直接关注序列中任意位置，从而建模长距离依赖，且易于并行计算。', tags: ['Transformer', '注意力'] },
            { t: 'multiple', d: '中等', s: '以下属于大模型推理加速常见手段的有？', o: ['KV Cache', '模型量化', '投机解码（Speculative Decoding）', '无限扩大上下文窗口'], a: [0, 1, 2], e: 'KV Cache 复用历史键值、量化降低精度开销、投机解码用小模型草拟大模型验证；扩大上下文反而增加计算量。', tags: ['推理优化', '量化'] },
            { t: 'judge', d: '简单', s: '温度（Temperature）参数越低，模型生成结果通常越随机。', a: [1], e: '温度越低，概率分布越尖锐，输出越确定；温度越高越随机。', tags: ['采样', 'Temperature'] },
            { t: 'short', d: '中等', s: '解释 LoRA 微调的基本原理，并说明它的主要优势。', a: [], at: 'LoRA 冻结预训练模型的原始权重，在注意力等线性层旁注入低秩分解矩阵 A、B，仅训练这两个小矩阵。因此可训练参数大幅减少，显存占用低、训练快，并能以插件方式切换不同任务的适配器，避免全量微调带来的灾难性遗忘。', e: '说明低秩分解与冻结原权重两个关键点，再补充参数效率。', tags: ['LoRA', '微调'] }
          ]
        },
        {
          id: 'st2', name: '微调与对齐', icon: '🎯', qs: [
            { t: 'single', d: '中等', s: '监督微调（SFT）阶段最常用的损失函数是？', o: ['交叉熵损失', '均方误差', '对比损失', '强化学习奖励'], a: [0], e: 'SFT 以「输入 → 目标输出」的方式训练，逐 token 计算交叉熵损失。', tags: ['SFT', '损失函数'] },
            { t: 'multiple', d: '困难', s: 'RLHF 流程通常包含以下哪些步骤？', o: ['监督微调（SFT）', '训练奖励模型', '使用 PPO 优化策略', '删除全部原始数据'], a: [0, 1, 2], e: '经典 RLHF 三步：SFT → 人类偏好数据训练奖励模型 → PPO 等算法优化策略模型。', tags: ['RLHF', '对齐'] },
            { t: 'judge', d: '中等', s: 'DPO 无需显式训练奖励模型即可直接优化偏好。', a: [0], e: 'DPO 通过偏好数据构造隐式奖励，用解析目标直接优化策略，省去奖励模型与在线采样。', tags: ['DPO', '偏好优化'] },
            { t: 'short', d: '困难', s: '对比 RLHF 与 DPO 的差异和适用场景。', a: [], at: 'RLHF 需要训练奖励模型并进行在线策略优化，流程复杂、成本高，但对复杂偏好与探索空间的可控性更强；DPO 直接用偏好对构造损失优化策略，训练稳定、实现简单、成本低，适合有高质量偏好数据、追求快速迭代的场景。若需要多轮在线探索或奖励可解释性，RLHF 更合适。', e: '从流程复杂度、训练成本、稳定性与适用条件四方面对比。', tags: ['RLHF', 'DPO'] }
          ]
        }
      ]
    },

    'embodied': {
      name: 'AI具身智能机器人开发', icon: '🦾', color: '#0ea5e9', tag: 'SLAM · 控制 · 感知',
      desc: '连接感知、决策与执行，构建能理解并作用于物理世界的机器人系统。',
      stages: [
        {
          id: 'st1', name: '感知与定位', icon: '📡', qs: [
            { t: 'single', d: '中等', s: 'SLAM 的主要目标是？', o: ['同时完成定位与建图', '训练语言模型', '进行图像分类', '实现语音识别'], a: [0], e: 'SLAM（Simultaneous Localization and Mapping）在未知环境中一边估计自身位姿，一边构建环境地图。', tags: ['SLAM', '定位'] },
            { t: 'multiple', d: '中等', s: '机器人定位中常用的传感器包括？', o: ['激光雷达', 'IMU', '相机', 'GPS'], a: [0, 1, 2, 3], e: '激光雷达、IMU、相机与 GPS 都可提供定位相关观测，常通过多传感器融合提升鲁棒性。', tags: ['传感器', '多源融合'] },
            { t: 'judge', d: '简单', s: 'IMU 可以直接提供机器人的绝对位置信息。', a: [1], e: 'IMU 测量角速度与加速度，积分可得相对运动，但存在漂移，不能直接给出绝对位置。', tags: ['IMU'] },
            { t: 'short', d: '中等', s: '简述视觉 SLAM 前端与后端的分工。', a: [], at: '前端负责从图像序列中提取特征、做特征匹配与帧间位姿估计，并维护关键帧与地图点，强调实时性；后端对前端产生的位姿与地图进行全局优化（如光束法平差、位姿图优化），消除累积误差，强调一致性。两者通过关键帧与地图点交互。', e: '突出实时性与全局一致性两类职责。', tags: ['视觉SLAM', '架构'] }
          ]
        },
        {
          id: 'st2', name: '运动控制', icon: '⚙️', qs: [
            { t: 'single', d: '困难', s: '机械臂逆运动学解决的核心问题是？', o: ['已知末端位姿求解关节角', '已知关节角求解末端位姿', '选择电机型号', '进行路径平滑'], a: [0], e: '逆运动学（IK）是在给定末端期望位姿的条件下，反解各关节角度；正运动学则相反。', tags: ['逆运动学', '机械臂'] },
            { t: 'multiple', d: '中等', s: '经典 PID 控制器包含哪些项？', o: ['比例（P）', '积分（I）', '微分（D）', '积分饱和限幅'], a: [0, 1, 2], e: 'PID 由比例、积分、微分三项组成；积分限幅是工程上的抗饱和处理，不是 PID 的基本组成项。', tags: ['PID', '控制'] },
            { t: 'judge', d: '中等', s: '力控可以提升机器人与环境交互时的安全性。', a: [0], e: '力控能感知并限制接触力，在装配、抓取、人机协作中避免过载与损伤。', tags: ['力控', '安全'] },
            { t: 'short', d: '困难', s: '说明在抓取任务中如何结合视觉伺服与力反馈。', a: [], at: '先用相机检测目标位姿，引导机械臂接近并调整末端姿态（视觉伺服闭环）；接触后切换为力/位混合控制，通过力传感器判断是否夹稳并限制夹持力，避免滑落或压损；若抓取失败，依据力反馈与视觉重检测进行重试。整个过程中视觉负责「对得准」，力反馈负责「抓得稳、抓得安全」。', e: '分接近、接触、抓取确认三个阶段说明两类反馈的作用。', tags: ['视觉伺服', '力反馈'] }
          ]
        }
      ]
    },

    'embedded': {
      name: 'AI嵌入式_机器人开发', icon: '🔌', color: '#14b8a6', tag: 'RTOS · 边缘AI · 总线',
      desc: '在资源受限的硬件上运行智能算法，打通实时控制与端侧推理。',
      stages: [
        {
          id: 'st1', name: '嵌入式基础', icon: '🧱', qs: [
            { t: 'single', d: '简单', s: '在嵌入式系统中，中断相比轮询的主要优势是？', o: ['实时响应外部事件', '占用内存更少', '一定更省电', '调试更方便'], a: [0], e: '中断由事件触发，CPU 可及时响应而无需持续查询，实时性更好，但会带来上下文切换开销。', tags: ['中断', '实时性'] },
            { t: 'multiple', d: '中等', s: '以下属于常见嵌入式通信总线的有？', o: ['UART', 'I2C', 'SPI', 'HTTP'], a: [0, 1, 2], e: 'UART、I2C、SPI 是板级/设备级通信总线；HTTP 是应用层协议，不属于嵌入式总线。', tags: ['总线', 'UART'] },
            { t: 'judge', d: '简单', s: 'FreeRTOS 中允许存在多个相同优先级的任务。', a: [0], e: 'FreeRTOS 支持相同优先级任务，按时间片轮转调度；不同优先级则按抢占式调度。', tags: ['FreeRTOS', '调度'] },
            { t: 'short', d: '中等', s: '简述 RTOS 中任务、队列与信号量的作用。', a: [], at: '任务是被调度的执行单元，拥有独立栈与优先级；队列用于任务间/中断与任务间传递数据，起到解耦与缓冲作用；信号量用于同步与互斥，二值信号量常做事件通知，计数信号量管理有限资源。', e: '分别说明三者职责，并指出队列传数据、信号量做同步的区别。', tags: ['RTOS', '任务通信'] }
          ]
        },
        {
          id: 'st2', name: '边缘AI部署', icon: '📟', qs: [
            { t: 'single', d: '中等', s: '在边缘设备上部署模型时，INT8 量化的主要收益是？', o: ['减少模型体积与推理延迟', '提高模型精度', '增加模型参数量', '提升显存位宽'], a: [0], e: 'INT8 用量化后的低比特整数表示权重与激活，显著降低存储与带宽需求，并利用整数指令加速推理，通常伴随少量精度损失。', tags: ['量化', '边缘部署'] },
            { t: 'multiple', d: '困难', s: 'TensorRT 部署优化常用的手段包括？', o: ['层融合', '量化', '内核自动调优', '增大训练 batch'], a: [0, 1, 2], e: 'TensorRT 通过层融合、精度校准/量化、内核自动调优等优化推理图；增大训练 batch 属于训练侧。', tags: ['TensorRT', '推理优化'] },
            { t: 'judge', d: '中等', s: '边缘设备算力有限，因此必须优先选择参数量最大的模型。', a: [1], e: '边缘部署应在精度、延迟、功耗、内存之间权衡，常用蒸馏、剪枝、量化等手段选择合适规模的模型。', tags: ['模型选型'] },
            { t: 'short', d: '困难', s: '面向摄像头端侧部署一个检测模型，请给出从训练到上线的优化流程。', a: [], at: '数据侧：采集真实场景数据并做增强，确定输入分辨率与类别。训练侧：选择轻量骨干（如 MobileNet/YOLO-nano），可用蒸馏提升小模型精度。部署侧：导出 ONNX，做算子兼容检查；采用 INT8 量化并用校准集评估精度损失；用推理引擎（TensorRT/NCNN）做图优化与内核调优；设计前处理/后处理与多线程流水线，压测端到端延迟与内存；灰度上线并监控漏检率与帧率。', e: '覆盖数据、训练、转换量化、引擎优化、上线监控五个阶段。', tags: ['端侧部署', 'YOLO'] }
          ]
        }
      ]
    },

    'testing': {
      name: 'AI测试', icon: '🧪', color: '#f59e0b', tag: '用例设计 · 模型评测 · 自动化',
      desc: '用工程化测试保障 AI 产品的质量、可靠性与安全性。',
      stages: [
        {
          id: 'st1', name: '测试基础', icon: '📋', qs: [
            { t: 'single', d: '简单', s: '等价类划分属于哪一类测试方法？', o: ['黑盒测试', '白盒测试', '性能测试', '安全测试'], a: [0], e: '等价类划分基于需求从外部行为设计用例，不关注内部代码结构，属于黑盒测试方法。', tags: ['黑盒测试', '用例设计'] },
            { t: 'multiple', d: '中等', s: '一份合格的缺陷报告应包含？', o: ['复现步骤', '预期结果', '实际结果', '对开发者的情绪评价'], a: [0, 1, 2], e: '缺陷报告需客观、可复现，包含环境、步骤、预期与实际结果等；情绪化评价不应出现。', tags: ['缺陷管理'] },
            { t: 'judge', d: '简单', s: '边界值分析通常与等价类划分结合使用。', a: [0], e: '边界值分析针对等价类边界取 min、min+1、max-1、max 等值，二者常配合覆盖更多缺陷。', tags: ['边界值'] },
            { t: 'short', d: '中等', s: '针对用户登录功能，列出至少三类测试场景。', a: [], at: '① 正常登录：正确手机号 + 正确密码，验证跳转与登录态。② 异常登录：密码错误、账号不存在、验证码错误、连续失败触发锁定。③ 边界与格式：手机号 10/11/12 位、密码长度边界、特殊字符。④ 安全：SQL 注入、暴力破解频控、Session 过期。⑤ 兼容性：不同浏览器与屏幕尺寸。', e: '按正常、异常、边界、安全、兼容等维度组织。', tags: ['登录测试', '场景设计'] }
          ]
        },
        {
          id: 'st2', name: 'AI模型测试', icon: '🧠', qs: [
            { t: 'single', d: '中等', s: '评估分类模型最常用的指标组合是？', o: ['准确率 / 精确率 / 召回率 / F1', 'QPS / 响应时间', 'CPU 占用 / 内存', '代码覆盖率 / 圈复杂度'], a: [0], e: '分类任务常用混淆矩阵衍生的准确率、精确率、召回率与 F1；QPS、资源占用属于性能指标。', tags: ['模型评测', '指标'] },
            { t: 'multiple', d: '困难', s: '大模型评测中常见的风险维度包括？', o: ['幻觉', '偏见与歧视', '安全对齐', '字体颜色'], a: [0, 1, 2], e: '幻觉、偏见、安全对齐都是大模型质量与合规评估的核心维度；字体颜色与模型能力无关。', tags: ['大模型评测', '安全'] },
            { t: 'judge', d: '中等', s: '大模型输出具有随机性，因此测试用例需要做多次采样与统计。', a: [0], e: '同一输入多次生成可能不同，需要多采样并统计通过率、稳定性等指标，而非单次判定。', tags: ['采样', '稳定性'] },
            { t: 'short', d: '困难', s: '设计一套针对客服大模型的评测方案，说明数据集、指标与判定方式。', a: [], at: '数据集：构建覆盖常见意图、长尾问题、敏感问题、对抗问题的金标集，并保留真实日志抽样。指标：任务完成率、答案正确率、引用准确率、幻觉率、拒答得当率、响应时延、安全违规率。判定：客观题用精确匹配/规则校验，开放题用 LLM-as-judge + 人工抽检双评；多次采样统计均值与方差；设置准入门槛与回归基线，badcase 回流。', e: '从数据集、指标体系、判定方式、回归机制四部分回答。', tags: ['评测方案', 'LLM-as-judge'] }
          ]
        }
      ]
    },

    'ops': {
      name: 'AI运维', icon: '🛠️', color: '#ef4444', tag: '监控 · 容器 · AIOps',
      desc: '用自动化与智能化手段保障服务稳定，从故障响应走向主动预防。',
      stages: [
        {
          id: 'st1', name: '运维基础', icon: '🖥️', qs: [
            { t: 'single', d: '简单', s: 'Linux 中查看日志文件实时追加内容的常用命令是？', o: ['tail -f', 'ls -l', 'cd', 'chmod'], a: [0], e: 'tail -f 会持续输出文件新增内容，常用于跟踪运行日志。', tags: ['Linux', '日志'] },
            { t: 'multiple', d: '中等', s: '容器化部署的常见收益包括？', o: ['环境一致性', '快速扩缩容', '进程级隔离', '彻底消除线上故障'], a: [0, 1, 2], e: '容器带来环境一致、弹性伸缩与隔离；但故障仍可能由代码、配置、依赖等引起，不能「彻底消除」。', tags: ['容器', 'Docker'] },
            { t: 'judge', d: '简单', s: '完善的监控告警应同时覆盖资源、服务与业务指标。', a: [0], e: '资源指标发现容量问题，服务指标反映可用性，业务指标反映真实用户体验，三者互补。', tags: ['监控', '告警'] },
            { t: 'short', d: '中等', s: '线上服务响应变慢，请给出你的排查思路。', a: [], at: '先确认影响范围与时间点，查看监控大盘（CPU、内存、IO、网络、QPS、P99 延迟、错误率）；对比最近变更（发布、配置、流量）；按链路排查网关、应用、缓存、数据库、下游依赖；查看日志与慢查询、线程/连接池状态；必要时抓取火焰图定位热点；确认根因后先止损（回滚、限流、扩容），再做复盘与长期优化。', e: '按「确认现象 → 对比变更 → 分层定位 → 止损 → 复盘」展开。', tags: ['排障', 'SRE'] }
          ]
        },
        {
          id: 'st2', name: 'AIOps 实践', icon: '📈', qs: [
            { t: 'single', d: '中等', s: 'AIOps 中异常检测的主要价值是？', o: ['及早发现异常并辅助定位', '完全替代所有运维人员', '提升硬件主频', '减少日志采集量'], a: [0], e: '异常检测从海量指标与日志中及时发现偏离基线的信号，缩短发现时间并辅助根因定位，但不能完全替代人。', tags: ['AIOps', '异常检测'] },
            { t: 'multiple', d: '困难', s: '构建 AIOps 平台通常需要具备哪些能力？', o: ['指标采集与时序存储', '日志聚类与分析', '告警收敛与关联', '自动修复全部故障'], a: [0, 1, 2], e: '数据采集、日志分析、告警治理是基础能力；自动修复只能覆盖部分确定性场景，无法「全部故障」。', tags: ['AIOps', '平台'] },
            { t: 'judge', d: '中等', s: '告警风暴时应该首先增加告警条数以便覆盖所有问题。', a: [1], e: '告警风暴时需要做收敛、聚合与降噪，定位根因告警，盲目增加告警只会加剧噪声。', tags: ['告警治理'] },
            { t: 'short', d: '困难', s: '如何利用日志与指标数据构建一个告警根因分析流程？', a: [], at: '① 数据统一：指标、日志、调用链按服务与时间对齐。② 告警聚合：按拓扑与时间窗口合并同源告警，识别根因候选。③ 特征分析：对异常时段的指标做突变检测，对日志做模板聚类与错误突增分析。④ 关联定位：结合服务依赖图与调用链，从下游到上游追溯。⑤ 输出与闭环：给出根因候选与置信度，推送处置建议，并把人工确认结果回流为训练样本。', e: '强调数据关联、告警收敛、依赖拓扑与反馈闭环。', tags: ['根因分析', 'AIOps'] }
          ]
        }
      ]
    },

    'vision': {
      name: 'AI视觉设计', icon: '🎨', color: '#ec4899', tag: '设计系统 · AIGC · 视觉规范',
      desc: '把审美与效率结合，用 AI 工具构建一致、可交付的视觉体验。',
      stages: [
        {
          id: 'st1', name: '视觉基础', icon: '🌈', qs: [
            { t: 'single', d: '简单', s: '在配色理论中，互补色指的是？', o: ['色环上相对的颜色', '色环上相邻的颜色', '同一颜色的不同明度', '黑、白、灰'], a: [0], e: '互补色位于色环相对位置，对比强烈，适合强调与视觉焦点；相邻色为类似色。', tags: ['配色', '色环'] },
            { t: 'multiple', d: '中等', s: '一份完整的视觉规范通常包含？', o: ['色彩体系', '字体层级', '间距与栅格', '组件状态规范'], a: [0, 1, 2, 3], e: '色彩、字体、间距栅格、组件状态共同保证多人协作下的视觉一致性。', tags: ['设计系统', '规范'] },
            { t: 'judge', d: '简单', s: '对比度不足会影响界面的可读性与无障碍体验。', a: [0], e: '文本与背景对比度不足会让低视力用户难以辨认，WCAG 对正文对比度有明确要求。', tags: ['无障碍', '对比度'] },
            { t: 'short', d: '中等', s: '简述移动端界面中建立视觉层级的主要手段。', a: [], at: '通过字号与字重区分信息优先级；用留白与间距分组；用色彩对比突出主操作、弱化次要信息；用卡片、分割线与阴影划分区域；控制每屏主视觉焦点数量，并通过对齐与栅格保持秩序。', e: '从大小、颜色、空间、分组四个维度组织。', tags: ['视觉层级', '移动端'] }
          ]
        },
        {
          id: 'st2', name: 'AIGC 设计', icon: '✨', qs: [
            { t: 'single', d: '中等', s: '文生图流程中，Negative Prompt 的作用是？', o: ['排除不希望出现的元素', '提升输出分辨率', '指定随机种子', '压缩图片体积'], a: [0], e: 'Negative Prompt 描述需要规避的内容（如低质量、多余手指），引导模型远离这些特征。', tags: ['AIGC', '提示词'] },
            { t: 'multiple', d: '困难', s: '提升 AI 生成图可用性的方法包括？', o: ['优化提示词结构', '控制构图与镜头语言', '局部重绘迭代细节', '完全随机不设约束'], a: [0, 1, 2], e: '结构化提示词、构图控制与局部重绘能显著提升可用性；完全随机难以稳定产出。', tags: ['AIGC', '工作流'] },
            { t: 'judge', d: '中等', s: 'AIGC 生成素材用于商业项目时，需要注意版权与授权合规。', a: [0], e: '需确认模型许可、训练数据来源与商用条款，并保留生成过程记录，降低法律风险。', tags: ['版权', '合规'] },
            { t: 'short', d: '困难', s: '为一个品牌活动设计一套 AIGC 视觉稿，说明提示词结构与迭代流程。', a: [], at: '先明确品牌调性、受众与投放场景，提取关键词（主体、风格、光线、色彩、构图、画幅）。提示词按「主体 + 场景 + 风格 + 光线 + 镜头 + 画质」结构化，并设置负面词。迭代时先生成低分辨率多方案筛选，再固定种子与构图做局部重绘，统一色彩与字体排版，最后做合规检查与多尺寸适配。', e: '强调品牌约束、结构化提示词与「粗筛 → 精修 → 统一」的迭代流程。', tags: ['AIGC', '品牌视觉'] }
          ]
        }
      ]
    },

    'video': {
      name: 'AI视频与短剧创作', icon: '🎬', color: '#f97316', tag: '分镜 · AI视频 · 叙事',
      desc: '从脚本到成片，用 AI 工作流完成有节奏、有情绪的短片创作。',
      stages: [
        {
          id: 'st1', name: '创作基础', icon: '🎞️', qs: [
            { t: 'single', d: '简单', s: '视频分镜中，以下哪项不属于景别？', o: ['特写', '近景', '全景', '混音'], a: [3], e: '景别描述取景范围（远景、全景、中景、近景、特写）；混音属于声音后期环节。', tags: ['分镜', '景别'] },
            { t: 'multiple', d: '中等', s: '一条完整的短视频通常包含哪些基础构成？', o: ['画面', '声音', '字幕', '剪辑节奏'], a: [0, 1, 2, 3], e: '画面、声音、字幕与剪辑节奏共同决定短视频的信息传达与观看体验。', tags: ['短视频', '构成'] },
            { t: 'judge', d: '简单', s: '短视频的前 3 秒通常决定用户是否继续观看。', a: [0], e: '开头需快速建立冲突、悬念或利益点，降低划走率，是短视频叙事的关键。', tags: ['黄金3秒'] },
            { t: 'short', d: '中等', s: '写一个 30 秒产品短视频的分镜思路。', a: [], at: '0-3s：痛点场景特写 + 字幕抛出问题，抓住注意力；3-10s：产品出现，展示核心功能（近景/特写），配合节奏点；10-20s：使用前后对比 + 用户证言，建立信任；20-27s：卖点快切 + 品牌露出；27-30s：行动号召与购买入口。整体保持一个情绪主线，转场服务于节奏。', e: '按时间轴写清景别、画面内容与信息目的。', tags: ['分镜', '产品视频'] }
          ]
        },
        {
          id: 'st2', name: 'AI视频工作流', icon: '🎥', qs: [
            { t: 'single', d: '中等', s: '图生视频中，首帧控制的主要作用是？', o: ['锚定画面起点与风格', '控制音频轨道', '自动增加视频时长', '生成字幕'], a: [0], e: '首帧决定视频起始构图、角色与色调，是保持角色和风格一致性的关键控制手段。', tags: ['图生视频', '首帧'] },
            { t: 'multiple', d: '困难', s: 'AI 视频工作流中常见的后期环节包括？', o: ['配音', '配乐', '剪辑', '色彩统一'], a: [0, 1, 2, 3], e: 'AI 生成片段后仍需配音、配乐、剪辑与调色统一，才能形成完整成片。', tags: ['后期', '工作流'] },
            { t: 'judge', d: '中等', s: 'AI 生成的视频可以完全跳过人工审片直接发布。', a: [1], e: 'AI 视频可能存在角色不一致、物理错误、合规风险，必须人工审片与修订。', tags: ['审片', '质量'] },
            { t: 'short', d: '困难', s: '用 AI 工具完成一支短剧预告片，请描述从脚本到成片的工作流。', a: [], at: '① 剧本与节奏：提炼核心冲突，写 60-90 秒预告结构（钩子 → 人物 → 冲突升级 → 悬念）。② 分镜与角色设定：输出分镜表，固定角色三视图与场景风格。③ 生成：文生图定关键帧，图生视频做镜头运动，保持首帧一致；补生成空镜与转场。④ 声音：AI 配音、音效与配乐，按情绪曲线铺排。⑤ 后期：剪辑卡点、统一色调、字幕与片名，人工审片修正穿帮与合规问题。⑥ 多版本导出适配投放平台。', e: '覆盖剧本、分镜、生成、声音、后期、审片六个环节。', tags: ['短剧', 'AI工作流'] }
          ]
        }
      ]
    }
  };

  const TYPE_LABEL = { single: '单选', multiple: '多选', judge: '判断', short: '简答' };
  const subjects = [];
  const allQuestions = [];

  Object.keys(RAW).forEach((sid, si) => {
    const raw = RAW[sid];
    const subject = {
      id: sid, name: raw.name, icon: raw.icon, color: raw.color, tag: raw.tag, desc: raw.desc,
      sort: si + 1, stages: [], courseCount: 0, routeCount: 0, questionCount: 0,
      createdAt: '2026-08-' + String(10 + si).padStart(2, '0')
    };
    raw.stages.forEach((stRaw, sti) => {
      const stage = { id: sid + '-' + stRaw.id, name: stRaw.name, icon: stRaw.icon, subjectId: sid, enabled: true, sort: sti + 1, questions: [] };
      stRaw.qs.forEach((q, qi) => {
        const id = `${sid}-${stRaw.id}-q${qi + 1}`;
        const h = hash(id);
        const question = {
          id,
          subjectId: sid, subjectName: raw.name,
          stageId: stage.id, stageName: stRaw.name,
          type: TYPE_LABEL[q.t], typeKey: q.t,
          difficulty: q.d,
          stem: q.s,
          options: q.t === 'short' ? [] : (q.o || ['正确', '错误']),
          answer: q.a,
          answerText: q.at || '',
          explanation: q.e || '',
          tags: q.tags || [],
          attempts: 120 + (h % 880),
          correctRate: 48 + (h % 45),
          createdAt: '2026-09-' + String(2 + (h % 26)).padStart(2, '0') + ' ' + String(9 + (h % 9)).padStart(2, '0') + ':' + String(h % 60).padStart(2, '0')
        };
        stage.questions.push(question);
        allQuestions.push(question);
      });
      subject.stages.push(stage);
      subject.questionCount += stage.questions.length;
    });
    subjects.push(subject);
  });

  /* ---------- B 站课程 ---------- */
  const courses = [
    { id: 'c1', name: '智能体开发实战：从 0 到 1 构建 AI Agent', bv: 'BV1xx411c7mD', duration: 320, cover: 'agent', subjectIds: ['ai-agent'], source: 'B站', url: 'https://www.bilibili.com/video/BV1xx411c7mD', createdAt: '2026-09-01' },
    { id: 'c2', name: 'RAG 从入门到企业级知识库', bv: 'BV1Ab4y1Q7Kx', duration: 240, cover: 'rag', subjectIds: ['ai-agent'], source: 'B站', url: 'https://www.bilibili.com/video/BV1Ab4y1Q7Kx', createdAt: '2026-09-02' },
    { id: 'c3', name: '提示词工程精讲：让模型稳定听话', bv: 'BV1cd4y1x7Yp', duration: 160, cover: 'prompt', subjectIds: ['ai-agent'], source: 'B站', url: 'https://www.bilibili.com/video/BV1cd4y1x7Yp', createdAt: '2026-09-03' },
    { id: 'c4', name: '大模型原理与微调系统课', bv: 'BV1ef4y1z7Wq', duration: 420, cover: 'llm', subjectIds: ['llm'], source: 'B站', url: 'https://www.bilibili.com/video/BV1ef4y1z7Wq', createdAt: '2026-09-04' },
    { id: 'c5', name: 'LoRA 微调实战：低成本定制你的模型', bv: 'BV1gh4y1a7Vr', duration: 180, cover: 'lora', subjectIds: ['llm'], source: 'B站', url: 'https://www.bilibili.com/video/BV1gh4y1a7Vr', createdAt: '2026-09-05' },
    { id: 'c6', name: '具身智能导论：机器人如何理解世界', bv: 'BV1ij4y1b7Xs', duration: 300, cover: 'robot', subjectIds: ['embodied'], source: 'B站', url: 'https://www.bilibili.com/video/BV1ij4y1b7Xs', createdAt: '2026-09-06' },
    { id: 'c7', name: '机器人视觉 SLAM 实战', bv: 'BV1kl4y1c7Yt', duration: 360, cover: 'slam', subjectIds: ['embodied'], source: 'B站', url: 'https://www.bilibili.com/video/BV1kl4y1c7Yt', createdAt: '2026-09-07' },
    { id: 'c8', name: '嵌入式 RTOS 入门到项目实战', bv: 'BV1mn4y1d7Zu', duration: 220, cover: 'rtos', subjectIds: ['embedded'], source: 'B站', url: 'https://www.bilibili.com/video/BV1mn4y1d7Zu', createdAt: '2026-09-08' },
    { id: 'c9', name: '边缘 AI 部署：从 PyTorch 到端侧', bv: 'BV1op4y1e7Av', duration: 260, cover: 'edge', subjectIds: ['embedded'], source: 'B站', url: 'https://www.bilibili.com/video/BV1op4y1e7Av', createdAt: '2026-09-09' },
    { id: 'c10', name: 'AI 测试体系课：质量保障新范式', bv: 'BV1qr4y1f7Bw', duration: 200, cover: 'test', subjectIds: ['testing'], source: 'B站', url: 'https://www.bilibili.com/video/BV1qr4y1f7Bw', createdAt: '2026-09-10' },
    { id: 'c11', name: 'AIOps 智能运维实战', bv: 'BV1st4y1g7Cx', duration: 280, cover: 'ops', subjectIds: ['ops'], source: 'B站', url: 'https://www.bilibili.com/video/BV1st4y1g7Cx', createdAt: '2026-09-11' },
    { id: 'c12', name: 'AIGC 视觉设计：从灵感到落地', bv: 'BV1uv4y1h7Dy', duration: 230, cover: 'design', subjectIds: ['vision'], source: 'B站', url: 'https://www.bilibili.com/video/BV1uv4y1h7Dy', createdAt: '2026-09-12' },
    { id: 'c13', name: 'AI 短视频创作全流程', bv: 'BV1wx4y1i7Ez', duration: 210, cover: 'video', subjectIds: ['video'], source: 'B站', url: 'https://www.bilibili.com/video/BV1wx4y1i7Ez', createdAt: '2026-09-13' },
    { id: 'c14', name: '短剧叙事与分镜设计', bv: 'BV1yz4y1j7Fa', duration: 190, cover: 'story', subjectIds: ['video'], source: 'B站', url: 'https://www.bilibili.com/video/BV1yz4y1j7Fa', createdAt: '2026-09-14' },
    { id: 'c15', name: 'Transformer 架构深入解析', bv: 'BV1aa4y1k7Gb', duration: 380, cover: 'transformer', subjectIds: ['llm'], source: 'B站', url: 'https://www.bilibili.com/video/BV1aa4y1k7Gb', createdAt: '2026-09-15' },
    { id: 'c16', name: '多智能体协作系统设计', bv: 'BV1bc4y1l7Hc', duration: 250, cover: 'multi', subjectIds: ['ai-agent', 'llm'], source: 'B站', url: 'https://www.bilibili.com/video/BV1bc4y1l7Hc', createdAt: '2026-09-16' },
    { id: 'c17', name: '大模型应用安全与合规（其他平台）', bv: '', duration: 150, cover: 'security', subjectIds: ['llm'], source: '其他', url: 'https://example.com/course/security', createdAt: '2026-09-17' }
  ];

  /* 课程封面渐变 */
  const coverMap = {
    agent: 'linear-gradient(135deg,#4f46e5,#7c3aed)', rag: 'linear-gradient(135deg,#0ea5e9,#06b6d4)',
    prompt: 'linear-gradient(135deg,#f59e0b,#f97316)', llm: 'linear-gradient(135deg,#8b5cf6,#6366f1)',
    lora: 'linear-gradient(135deg,#ec4899,#f43f5e)', robot: 'linear-gradient(135deg,#0ea5e9,#6366f1)',
    slam: 'linear-gradient(135deg,#14b8a6,#0ea5e9)', rtos: 'linear-gradient(135deg,#64748b,#334155)',
    edge: 'linear-gradient(135deg,#10b981,#0d9488)', test: 'linear-gradient(135deg,#f59e0b,#eab308)',
    ops: 'linear-gradient(135deg,#ef4444,#f97316)', design: 'linear-gradient(135deg,#ec4899,#a855f7)',
    video: 'linear-gradient(135deg,#f97316,#ef4444)', story: 'linear-gradient(135deg,#7c3aed,#db2777)',
    transformer: 'linear-gradient(135deg,#4f46e5,#0ea5e9)', multi: 'linear-gradient(135deg,#06b6d4,#10b981)',
    security: 'linear-gradient(135deg,#334155,#0f172a)'
  };
  const coverEmoji = { agent: '🤖', rag: '📚', prompt: '✍️', llm: '🧠', lora: '🔧', robot: '🦾', slam: '🗺️', rtos: '⏱️', edge: '📟', test: '🧪', ops: '🛠️', design: '🎨', video: '🎬', story: '📖', transformer: '🔬', multi: '🕸️', security: '🛡️' };

  function subjectName(sid) {
    const s = subjects.find((x) => x.id === sid);
    return s ? s.name : '其他学科';
  }

  /* ---------- 学习路线 ---------- */
  const routes = [
    { id: 'r1', subjectId: 'ai-agent', name: 'AI 智能体工程师进阶路线', audience: '有 Python 基础，想转型 AI 应用开发的同学', desc: '从提示词工程出发，逐步掌握 RAG、工具调用与多智能体协作，完成可上线的 AI 应用。', courseIds: ['c3', 'c1', 'c2', 'c16'], enabled: true, sort: 1 },
    { id: 'r2', subjectId: 'ai-agent', name: '智能体快速入门', audience: '零基础体验 AI 应用开发', desc: '用最短路径建立智能体开发认知，适合作为入门第一课。', courseIds: ['c3', 'c1'], enabled: true, sort: 2 },
    { id: 'r3', subjectId: 'llm', name: '大模型应用开发工程师', audience: '希望深入理解并定制大模型的开发者', desc: '从 Transformer 原理到 LoRA 微调，建立完整的大模型工程能力。', courseIds: ['c4', 'c15', 'c5'], enabled: true, sort: 1 },
    { id: 'r4', subjectId: 'embodied', name: '具身智能入门路线', audience: '机器人、自动化相关专业学生', desc: '理解感知、定位与运动控制，建立具身智能的系统视角。', courseIds: ['c6', 'c7'], enabled: true, sort: 1 },
    { id: 'r5', subjectId: 'embedded', name: '嵌入式 AI 部署路线', audience: '嵌入式开发工程师', desc: '从 RTOS 基础到边缘模型部署，打通端侧智能的最后一公里。', courseIds: ['c8', 'c9'], enabled: true, sort: 1 },
    { id: 'r6', subjectId: 'testing', name: 'AI 测试工程师路线', audience: '测试工程师、质量保障从业者', desc: '掌握 AI 产品的测试方法与模型评测体系。', courseIds: ['c10'], enabled: true, sort: 1 },
    { id: 'r7', subjectId: 'ops', name: 'AIOps 智能运维路线', audience: '运维、SRE 从业者', desc: '用数据与智能化手段提升运维效率与稳定性。', courseIds: ['c11'], enabled: true, sort: 1 },
    { id: 'r8', subjectId: 'vision', name: 'AIGC 视觉设计路线', audience: '设计师、视觉创作者', desc: '把 AIGC 融入设计工作流，提升创意产出效率。', courseIds: ['c12'], enabled: true, sort: 1 },
    { id: 'r9', subjectId: 'video', name: 'AI 短剧创作路线', audience: '短视频创作者、编导', desc: '从分镜脚本到 AI 成片，完成一支属于你的短剧。', courseIds: ['c13', 'c14'], enabled: true, sort: 1 }
  ];

  courses.forEach((c) => {
    c.subjectNames = c.subjectIds.map(subjectName);
    c.primarySubject = subjectName(c.subjectIds[0]);
  });
  subjects.forEach((s) => {
    s.courseCount = courses.filter((c) => c.subjectIds.includes(s.id)).length;
    s.routeCount = routes.filter((r) => r.subjectId === s.id && r.enabled).length;
  });

  /* 其他学科（仅课程库/路线使用） */
  const otherSubject = { id: 'other', name: '其他学科', icon: '📚', color: '#64748b', desc: '暂未归入具体学科方向的课程与内容。', stages: [], courseCount: 0, routeCount: 0, questionCount: 0 };

  /* ---------- 面试方向与题库 ---------- */
  const directions = [
    'AI应用与智能体开发', 'AI大模型开发', 'AI具身智能机器人开发',
    'AI嵌入式_机器人开发', 'AI测试', 'AI运维', 'AI视觉设计', 'AI视频与短剧创作'
  ];

  const specificQuestions = {
    'AI应用与智能体开发': [
      '如何设计一个支持多工具调用的智能体？请说明规划、执行与结果校验的链路。',
      'RAG 召回结果不准确时，你会从哪些层面进行优化？',
      '如何控制 Agent 的幻觉与越权操作？',
      '请讲讲你对 Function Calling 实现原理的理解。',
      '多轮对话中，智能体的记忆应该如何管理？',
      '如何评估一个智能体系统的效果？你会关注哪些指标？',
      '面对提示词注入攻击，你会如何设计防护策略？',
      '长任务 Agent 中途失败时，如何设计中断恢复机制？'
    ],
    'AI大模型开发': [
      '请解释 Transformer 中自注意力机制的计算过程与作用。',
      'LoRA 的原理是什么？在什么场景下你会选择它？',
      '如何降低大模型推理的显存占用与延迟？',
      'RLHF 与 DPO 有什么区别？分别适合什么场景？',
      '长上下文场景下，你会如何优化模型的效率与效果？',
      '如何设计一套可信的大模型评测方案？',
      '微调数据应该如何构造与清洗？',
      '部署一个大模型时，如何估算所需显存？'
    ],
    'AI具身智能机器人开发': [
      '请描述视觉 SLAM 的整体流程，前端和后端分别做什么？',
      '从传感器输入到机器人执行动作，完整链路是怎样的？',
      '机械臂逆运动学解决什么问题？有哪些常见解法？',
      '抓取任务中如何结合视觉伺服与力反馈？',
      '仿真环境训练的策略如何更好地迁移到真机？',
      '多传感器融合时，如何做时间同步与坐标统一？',
      '人机协作场景下，如何保障机器人本体的安全？',
      '强化学习在机器人运动控制中如何落地？'
    ],
    'AI嵌入式_机器人开发': [
      'RTOS 的任务调度机制是怎样的？和裸机开发有什么区别？',
      '中断和轮询分别适合什么场景？',
      '如何把一个大模型或检测模型部署到资源受限的边缘设备？',
      '摄像头数据从采集到推理的链路如何设计？',
      'UART、I2C、SPI 如何选型？各自有什么特点？',
      '实时性要求高的系统中，你会如何分析和保障时延？',
      '嵌入式设备的功耗优化有哪些常用手段？',
      'OTA 升级方案如何设计才能保证可靠与可回滚？'
    ],
    'AI测试': [
      '拿到一个新功能需求，你如何设计测试用例？',
      '大模型应用和传统软件在测试上有什么差异？',
      '如何搭建一套可持续运行的自动化测试体系？',
      '接口测试你会重点关注哪些方面？',
      '如何设计一个 AI 服务的性能测试方案？',
      '遇到偶现 bug，你会如何定位？',
      '你如何管理缺陷的全生命周期？',
      '如何评测一个大模型的幻觉与安全风险？'
    ],
    'AI运维': [
      '线上服务突然不可用，请描述你的应急处理流程。',
      'Kubernetes 中如何做服务扩缩容与滚动发布？',
      '你会如何搭建一套完整的监控告警体系？',
      '海量日志如何采集、存储与分析？',
      'AIOps 中的异常检测通常怎么做？',
      '灰度发布出问题时如何快速回滚？',
      '如何做容量规划，避免大促期间雪崩？',
      '生产环境的安全加固你会关注哪些点？'
    ],
    'AI视觉设计': [
      '你如何从零建立一套视觉设计规范？',
      'AI 工具在你的设计工作中承担什么角色？',
      '如何通过提示词控制生成图的风格一致性？',
      '多品牌并行时，如何保证视觉一致性？',
      '你如何处理无障碍与对比度问题？',
      '移动端视觉设计需要重点考虑什么？',
      '设计稿交付给开发时，你会包含哪些内容？',
      'AIGC 素材商用存在哪些版权风险？如何规避？'
    ],
    'AI视频与短剧创作': [
      '一条短视频的叙事结构应该如何设计？',
      '分镜脚本需要写清楚哪些信息？',
      '请描述你用 AI 完成一条视频的完整工作流。',
      '图生视频中，如何用首帧控制画面一致性？',
      '配音与配乐如何配合画面情绪？',
      '短剧的节奏如何设计才能留住观众？',
      '多个镜头之间如何保证角色外观一致？',
      'AI 生成视频在发布前需要做哪些质量检查？'
    ]
  };

  const commonQuestions = [
    '请先做一个简短的自我介绍，重点讲讲你和这个方向相关的经历。',
    '介绍一个你最有代表性的项目，你在其中承担了什么角色？',
    '讲一个你遇到过的最大技术难题，你是如何解决的？',
    '你如何保持对新技术的学习？最近在学什么？',
    '如果让你从零负责一个项目，你会如何拆解和推进？',
    '当你和团队对技术方案有分歧时，你会怎么处理？',
    '你如何看待 AI 对你这个岗位带来的变化？',
    '讲一次失败的经历，你从中收获了什么？',
    '你未来 1-3 年的职业规划是什么？',
    '你有什么问题想问我们？',
    '你如何平衡项目进度与技术质量？',
    '如果需求频繁变更，你会如何应对？'
  ];

  /* ---------- 学员端个人数据 ---------- */
  const profile = {
    name: '林小云', phone: '138****6621', phoneFull: '13800006621',
    email: 'xiaoyun.lin@example.com', gender: '保密',
    joinedAt: '2026-08-16', studyDays: 12, totalQuestions: 248, totalInterviews: 7,
    mistakes: 14, accuracy: 82, avatarColor: 'linear-gradient(135deg,#6366f1,#8b5cf6)'
  };

  const weekPractice = [
    { day: '周一', count: 18 }, { day: '周二', count: 32 }, { day: '周三', count: 12 },
    { day: '周四', count: 45 }, { day: '周五', count: 28 }, { day: '周六', count: 56 }, { day: '周日', count: 31 }
  ];

  /* ---------- 错题本 ---------- */
  const mistakes = [
    { qid: 'ai-agent-st2-q2', wrongCount: 4, correctStreak: 1, lastWrong: '2026-12-08', myAnswer: [0, 1], mastered: false },
    { qid: 'llm-st2-q4', wrongCount: 3, correctStreak: 0, lastWrong: '2026-12-07', myAnswerText: 'RLHF 和 DPO 都差不多，都是做对齐的。', mastered: false },
    { qid: 'embedded-st2-q1', wrongCount: 3, correctStreak: 2, lastWrong: '2026-12-07', myAnswer: [1], mastered: false },
    { qid: 'testing-st2-q1', wrongCount: 2, correctStreak: 0, lastWrong: '2026-12-06', myAnswer: [1], mastered: false },
    { qid: 'embodied-st1-q1', wrongCount: 2, correctStreak: 0, lastWrong: '2026-12-05', myAnswer: [2], mastered: false },
    { qid: 'vision-st1-q4', wrongCount: 1, correctStreak: 0, lastWrong: '2026-11-28', myAnswerText: '主要是用颜色区分。', mastered: false },
    { qid: 'video-st2-q1', wrongCount: 1, correctStreak: 0, lastWrong: '2026-11-22', myAnswer: [2], mastered: false },
    { qid: 'ops-st2-q1', wrongCount: 2, correctStreak: 3, lastWrong: '2026-11-18', myAnswer: [3], mastered: true },
    { qid: 'ops-st1-q1', wrongCount: 3, correctStreak: 3, lastWrong: '2026-11-15', myAnswer: [1], mastered: true }
  ];

  function questionById(id) { return allQuestions.find((q) => q.id === id) || null; }

  const mistakeItems = mistakes.map((m) => {
    const q = questionById(m.qid);
    return { ...m, question: q };
  }).filter((m) => m.question);

  /* ---------- 面试历史 ---------- */
  const interviewHistory = [
    { id: 'iv-h1', direction: 'AI应用与智能体开发', difficulty: '中等', count: 10, score: 8.4, duration: 1380, date: '2026-12-06 14:20', answered: 10, abilities: [8.6, 8.1, 8.8, 7.9, 8.2, 8.8] },
    { id: 'iv-h2', direction: 'AI应用与智能体开发', difficulty: '中等', count: 8, score: 7.9, duration: 1210, date: '2026-11-28 10:05', answered: 8, abilities: [8.0, 7.6, 8.2, 7.5, 7.8, 8.1] },
    { id: 'iv-h3', direction: 'AI大模型开发', difficulty: '困难', count: 5, score: 6.8, duration: 980, date: '2026-11-20 19:40', answered: 5, abilities: [6.4, 6.9, 7.0, 6.2, 7.1, 6.9] },
    { id: 'iv-h4', direction: 'AI应用与智能体开发', difficulty: '简单', count: 5, score: 8.8, duration: 760, date: '2026-11-12 16:30', answered: 5, abilities: [9.0, 8.5, 9.1, 8.6, 8.7, 9.0] },
    { id: 'iv-h5', direction: 'AI测试', difficulty: '中等', count: 5, score: 7.2, duration: 1020, date: '2026-11-02 09:15', answered: 5, abilities: [7.0, 7.3, 7.5, 6.8, 7.4, 7.2] }
  ];

  const abilityNames = ['专业知识', '逻辑表达', '项目经验', '问题拆解', '沟通表达', '学习潜力'];

  /* ---------- 管理端数据 ---------- */
  const students = [
    { id: 'stu1001', name: '林小云', phone: '13800006621', email: 'xiaoyun.lin@example.com', regAt: '2026-08-16 10:22', lastLogin: '2026-12-09 09:14', studyDays: 12, questions: 248, interviews: 7, status: '已启用' },
    { id: 'stu1002', name: '陈一鸣', phone: '13911112222', email: 'yiming.chen@example.com', regAt: '2026-08-18 14:05', lastLogin: '2026-12-08 21:30', studyDays: 26, questions: 512, interviews: 14, status: '已启用' },
    { id: 'stu1003', name: '苏晚晴', phone: '13722223333', email: 'wanqing.su@example.com', regAt: '2026-08-21 09:48', lastLogin: '2026-12-09 08:02', studyDays: 34, questions: 786, interviews: 21, status: '已启用' },
    { id: 'stu1004', name: '周子墨', phone: '13633334444', email: 'zimo.zhou@example.com', regAt: '2026-08-25 16:37', lastLogin: '2026-11-30 19:10', studyDays: 5, questions: 64, interviews: 1, status: '已禁用' },
    { id: 'stu1005', name: '何嘉宁', phone: '13544445555', email: 'jianing.he@example.com', regAt: '2026-09-01 11:20', lastLogin: '2026-12-07 13:44', studyDays: 18, questions: 331, interviews: 9, status: '已启用' },
    { id: 'stu1006', name: '许知远', phone: '13455556666', email: 'zhiyuan.xu@example.com', regAt: '2026-09-03 20:12', lastLogin: '2026-12-06 22:18', studyDays: 9, questions: 127, interviews: 3, status: '已启用' },
    { id: 'stu1007', name: '唐可欣', phone: '13366667777', email: 'kexin.tang@example.com', regAt: '2026-09-08 08:55', lastLogin: '2026-12-09 07:40', studyDays: 41, questions: 923, interviews: 18, status: '已启用' },
    { id: 'stu1008', name: '赵启航', phone: '13277778888', email: 'qihang.zhao@example.com', regAt: '2026-09-12 15:26', lastLogin: '2026-12-02 18:12', studyDays: 7, questions: 88, interviews: 2, status: '已禁用' },
    { id: 'stu1009', name: '沈书言', phone: '13188889999', email: 'shuyan.shen@example.com', regAt: '2026-09-19 10:03', lastLogin: '2026-12-08 11:05', studyDays: 22, questions: 402, interviews: 11, status: '已启用' },
    { id: 'stu1010', name: '顾南舟', phone: '13099990000', email: 'nanzhou.gu@example.com', regAt: '2026-09-24 17:44', lastLogin: '2026-12-05 20:26', studyDays: 14, questions: 209, interviews: 5, status: '已启用' },
    { id: 'stu1011', name: '李思齐', phone: '18800001111', email: 'siqi.li@example.com', regAt: '2026-10-02 13:18', lastLogin: '2026-12-09 10:01', studyDays: 30, questions: 655, interviews: 16, status: '已启用' },
    { id: 'stu1012', name: '王雨桐', phone: '18611112222', email: 'yutong.wang@example.com', regAt: '2026-10-11 19:36', lastLogin: '2026-12-04 15:50', studyDays: 3, questions: 41, interviews: 0, status: '已启用' }
  ];

  const adminUsers = [
    { id: 'u1', name: 'admin', realName: '超级管理员', phone: '13800000001', email: 'admin@yunshu.ai', role: '超级管理员', status: '已启用', lastLogin: '2026-12-09 09:00', createdAt: '2026-06-01', builtin: true },
    { id: 'u2', name: 'zhangshen', realName: '张审核', phone: '13800000002', email: 'zhang@yunshu.ai', role: '内容审核', status: '已启用', lastLogin: '2026-12-09 08:42', createdAt: '2026-07-12' },
    { id: 'u3', name: 'liyunying', realName: '李运营', phone: '13800000003', email: 'li@yunshu.ai', role: '运营人员', status: '已启用', lastLogin: '2026-12-08 20:16', createdAt: '2026-07-20' },
    { id: 'u4', name: 'wangyunwei', realName: '王运营', phone: '13800000004', email: 'wang@yunshu.ai', role: '运营人员', status: '已启用', lastLogin: '2026-12-08 18:33', createdAt: '2026-08-03' },
    { id: 'u5', name: 'chenjiao', realName: '陈审核', phone: '13800000005', email: 'chen@yunshu.ai', role: '内容审核', status: '已禁用', lastLogin: '2026-11-21 10:08', createdAt: '2026-08-15' },
    { id: 'u6', name: 'zhaoyunying', realName: '赵运营', phone: '13800000006', email: 'zhao@yunshu.ai', role: '运营人员', status: '已启用', lastLogin: '2026-12-07 14:55', createdAt: '2026-09-06' }
  ];

  const roleDefs = [
    { id: 'role1', name: '超级管理员', code: 'super_admin', desc: '系统内置唯一账号，拥有全部权限。', builtin: true, userCount: 1 },
    { id: 'role2', name: '内容审核', code: 'content_reviewer', desc: '查看全部内容并审核题目，无增删改权限。', builtin: true, userCount: 2 },
    { id: 'role3', name: '运营人员', code: 'operator', desc: '除系统管理与用户管理外的全部操作。', builtin: true, userCount: 3 }
  ];

  const permissionTree = [
    { group: '题库管理', items: ['查看', '新增', '编辑', '删除', '导入', '导出', '审核'] },
    { group: '面试题库管理', items: ['查看', '编辑', '删除', '检索测试'] },
    { group: '用户管理', items: ['查看', '新增', '编辑', '禁用'] },
    { group: '学习路线', items: ['查看', '新增', '编辑', '删除'] },
    { group: '学员管理', items: ['查看', '编辑', '删除'] },
    { group: '学科管理', items: ['查看', '新增', '编辑', '删除'] },
    { group: '课程库', items: ['查看', '新增', '编辑', '删除'] },
    { group: '数据看板', items: ['查看'] },
    { group: '系统管理', items: ['日志查看', '系统设置'] }
  ];

  function rolePermissions(role) {
    if (role === '超级管理员') return 'all';
    if (role === '内容审核') return ['题库管理-查看', '题库管理-审核', '面试题库管理-查看', '学习路线-查看', '学员管理-查看', '学科管理-查看', '课程库-查看', '数据看板-查看'];
    if (role === '运营人员') return 'operator';
    return [];
  }

  const logs = [
    { id: 'log20261209001', user: 'admin', action: '登录', type: '登录', target: '管理后台', ip: '192.168.1.12', time: '2026-12-09 09:00:12', detail: '超级管理员登录系统' },
    { id: 'log20261208002', user: 'liyunying', action: '新增', type: '新增·创建', target: '学习路线「AI 短剧创作路线」', ip: '192.168.1.28', time: '2026-12-08 17:42:05', detail: '创建学习路线，关联 2 门课程' },
    { id: 'log20261208003', user: 'zhangshen', action: '审核通过', type: '其他', target: '题目 #Q20261208', ip: '192.168.1.31', time: '2026-12-08 16:18:44', detail: '审核题目「RAG 召回噪声如何缓解」通过' },
    { id: 'log20261208004', user: 'wangyunwei', action: '修改', type: '修改·编辑', target: '课程「智能体开发实战」', ip: '192.168.1.22', time: '2026-12-08 14:05:31', detail: '更新课程时长与所属学科' },
    { id: 'log20261208005', user: 'liyunying', action: '禁用', type: '禁用·启用', target: '学员 周子墨', ip: '192.168.1.28', time: '2026-12-08 11:20:09', detail: '禁用学员账号，原因：异常刷题' },
    { id: 'log20261207006', user: 'admin', action: '导出', type: '其他', target: '学员列表', ip: '192.168.1.12', time: '2026-12-07 18:02:55', detail: '按筛选条件导出 12 条学员记录' },
    { id: 'log20261207007', user: 'zhangshen', action: '审核不通过', type: '其他', target: '题目 #Q20261201', ip: '192.168.1.31', time: '2026-12-07 15:40:18', detail: '选项与答案不一致，驳回修改' },
    { id: 'log20261207008', user: 'zhaoyunying', action: '新增', type: '新增·创建', target: 'B站课程「多智能体协作」', ip: '192.168.1.35', time: '2026-12-07 10:12:40', detail: '从 Excel 批量导入 1 门课程' },
    { id: 'log20261206009', user: 'admin', action: '修改', type: '修改·编辑', target: '系统设置 · 基本信息', ip: '192.168.1.12', time: '2026-12-06 20:30:22', detail: '更新平台名称与默认头像' },
    { id: 'log20261206010', user: 'liyunying', action: '上架', type: '其他', target: '题目 #Q20261203', ip: '192.168.1.28', time: '2026-12-06 16:55:03', detail: '批量上架 5 道题目' },
    { id: 'log20261205011', user: 'wangyunwei', action: '删除', type: '删除', target: '课程「旧版课程示例」', ip: '192.168.1.22', time: '2026-12-05 11:26:47', detail: '逻辑删除课程' },
    { id: 'log20261205012', user: 'zhangshen', action: '登录', type: '登录', target: '管理后台', ip: '192.168.1.31', time: '2026-12-05 09:01:33', detail: '内容审核登录系统' },
    { id: 'log20261204013', user: 'admin', action: '重置密码', type: '修改·编辑', target: '后台用户 陈审核', ip: '192.168.1.12', time: '2026-12-04 17:44:10', detail: '重置为默认密码' },
    { id: 'log20261204014', user: 'liyunying', action: '新增', type: '新增·创建', target: '学科「AI视频与短剧创作」', ip: '192.168.1.28', time: '2026-12-04 14:02:59', detail: '新增学科并添加 2 个阶段' },
    { id: 'log20261203015', user: 'zhaoyunying', action: '导出', type: '其他', target: '题库列表', ip: '192.168.1.35', time: '2026-12-03 19:18:24', detail: '按筛选导出 64 道题目' },
    { id: 'log20261203016', user: 'wangyunwei', action: '禁用', type: '禁用·启用', target: '学员 赵启航', ip: '192.168.1.22', time: '2026-12-03 10:36:08', detail: '禁用学员账号' },
    { id: 'log20261202017', user: 'admin', action: '新增', type: '新增·创建', target: '后台用户 赵运营', ip: '192.168.1.12', time: '2026-12-02 16:20:44', detail: '新增运营人员账号' },
    { id: 'log20261202018', user: 'zhangshen', action: '登录', type: '登录', target: '管理后台', ip: '192.168.1.31', time: '2026-12-02 08:58:17', detail: '内容审核登录系统' }
  ];

  const recentActivities = logs.slice(0, 6).map((l) => ({ user: l.user, action: l.action, detail: l.target, time: l.time.slice(5) }));

  const dashboard = {
    userGrowth: {
      '7': [12, 18, 15, 26, 22, 31, 28],
      '30': [8, 12, 10, 18, 15, 22, 19, 24, 21, 28, 25, 30, 27, 32, 29, 35, 31, 38, 34, 40, 37, 42, 39, 45, 41, 48, 44, 50, 47, 53],
      '90': [6, 9, 8, 14, 12, 17, 15, 21, 18, 24, 22, 27, 25, 31, 28, 34, 30, 37, 33, 40, 36, 43, 39, 46, 42, 49, 45, 52, 48, 55, 51, 58, 54, 61, 57, 64, 60, 67, 63, 70, 66, 73, 69, 76, 72, 79, 75, 82, 78, 85, 81, 88, 84, 91, 87, 94, 90, 97, 93, 100, 96, 103, 99, 106, 102, 109, 105, 112, 108, 115, 111, 118, 114, 121, 117, 124, 120, 127, 123, 130, 126, 133, 129, 136, 132, 139, 135, 142, 138, 145]
    },
    subjectDist: subjects.map((s, i) => ({ name: s.name, value: s.questionCount, color: s.color })),
    stats: { subjects: 9, questions: allQuestions.length, users: 1286, interviews: 3642 }
  };

  const interviewQuestionsAdmin = [];
  Object.keys(specificQuestions).forEach((dir, di) => {
    specificQuestions[dir].forEach((text, i) => {
      const h = hash(dir + i);
      interviewQuestionsAdmin.push({
        id: 'iq' + String(di * 10 + i + 1).padStart(3, '0'),
        direction: dir,
        stem: text,
        ref: '参考回答：结合项目实践，从问题背景、方案设计、权衡取舍与结果验证四个层面组织答案，突出关键决策与可量化收益。',
        theme: pick(['基础概念', '项目实践', '方案设计', '性能优化', '安全合规', '团队协作', '前沿趋势', '未分类'], h),
        difficulty: pick(['简单', '中等', '困难'], h >> 3),
        tags: pick([['agent', '架构'], ['RAG', '检索'], ['微调', '训练'], ['工程', '落地'], ['评测', '质量']], h >> 5),
        source: i % 5 === 4 ? '手动导入' : '手工录入',
        sourceFile: i % 5 === 4 ? '面试题补充_1208.xlsx · 第 ' + (i + 2) + ' 行' : '手工录入',
        createdAt: '2026-11-' + String(5 + (h % 24)).padStart(2, '0')
      });
    });
  });

  const themes = ['基础概念', '项目实践', '方案设计', '性能优化', '安全合规', '团队协作', '前沿趋势'];

  /* ---------- 导出 ---------- */
  global.DB = {
    subjects, allQuestions, courses, routes, directions, specificQuestions, commonQuestions,
    profile, weekPractice, mistakeItems, interviewHistory, abilityNames, students, adminUsers,
    roleDefs, permissionTree, rolePermissions, logs, recentActivities, dashboard,
    interviewQuestionsAdmin, themes, otherSubject,
    coverMap, coverEmoji, subjectName,
    questionById,
    subjectById: (id) => subjects.find((s) => s.id === id),
    courseById: (id) => courses.find((c) => c.id === id),
    routeById: (id) => routes.find((r) => r.id === id),
    routesBySubject: (sid) => routes.filter((r) => r.subjectId === sid && r.enabled),
    stageById: (id) => {
      for (const s of subjects) { const st = s.stages.find((x) => x.id === id); if (st) return { ...st, subject: s }; }
      return null;
    },
    interviewPool(direction) {
      const specific = specificQuestions[direction] || [];
      const common = commonQuestions;
      return [...specific.map((t) => ({ text: t, kind: '专业' })), ...common.map((t) => ({ text: t, kind: '综合' }))];
    },
    adminQuestionStatus(q, index) {
      const h = hash(q.id);
      const marks = ['已上架', '已上架', '已上架', '已上架', '已上架', '已上架', '待审核', '已下架', '已驳回', '草稿'];
      return marks[(h + index) % marks.length];
    },
    TYPE_LABEL,
    hash
  };
})(window);

package pass.analysis;

import midend.llvm.frame.IrBlock;
import midend.llvm.frame.IrFunction;
import midend.llvm.frame.IrModule;
import pass.Result;
import pass.apass.AnalysePass;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class DominanceAnalysis extends AnalysePass {
    private final Map<IrFunction, DominanceInfo> infos = new HashMap<>();

    public DominanceAnalysis(IrModule module) {
        super(module);
    }

    public DominanceInfo getInfo(IrFunction function) {
        return infos.get(function);
    }

    @Override
    public Result analyse() {
        for (IrFunction function : module.getFunctions()) {
            if (function.isLibrary() || function.getBlocks().isEmpty()) {
                continue;
            }
            infos.put(function, analyseFunction(function));
        }
        return new Result();
    }

    private DominanceInfo analyseFunction(IrFunction function) {
        List<IrBlock> blocks = function.getBlocks();
        IrBlock entry = blocks.getFirst();

        Map<IrBlock, Set<IrBlock>> dominatorSets = computeDominatorSets(entry, blocks);

        DominanceInfo info = new DominanceInfo();
        buildDominatorTree(entry, blocks, dominatorSets, info);
        computeDominanceFrontiers(blocks, info);

        return info;
    }

    /**
     * 支配集合数据流：Dom(entry) = {entry}，其余初始化为全集；
     * 反复迭代 Dom(n) = {n} ∪ (∩ Dom(前驱))，直到不动点。迭代顺序不影响结果。
     * 存在 O(\alpha(n)) 算法
     */
    private Map<IrBlock, Set<IrBlock>> computeDominatorSets(IrBlock entry, List<IrBlock> blocks) {
        Map<IrBlock, Set<IrBlock>> dominatorSets = new HashMap<>();
        for (IrBlock block: blocks) {
            dominatorSets.put(block,
                    block == entry ? new HashSet<>(Set.of(entry)) : new HashSet<>(blocks));
        }

        boolean changed = true;
        while (changed) {
            changed = false;
            for (IrBlock block: blocks) {
                if (block == entry) {
                    continue;
                }
                Set<IrBlock> dominators = intersectPredecessorDominators(block, dominatorSets);
                dominators.add(block);
                if (!dominators.equals(dominatorSets.get(block))) {
                    dominatorSets.put(block, dominators);
                    changed = true;
                }
            }
        }
        return dominatorSets;
    }

    private Set<IrBlock> intersectPredecessorDominators(IrBlock block,
                                                        Map<IrBlock, Set<IrBlock>> dominatorSets) {
        Set<IrBlock> intersection = null;
        for (IrBlock predecessor : block.getPredecessors()) {
            if (intersection == null) {
                intersection = new HashSet<>(dominatorSets.get(predecessor));
            } else {
                intersection.retainAll(dominatorSets.get(predecessor));
            }
        }
        return intersection == null ? new HashSet<>() : intersection;
    }

    private void buildDominatorTree(IrBlock entry, List<IrBlock> blocks,
                                    Map<IrBlock, Set<IrBlock>> dominatorSets, DominanceInfo info) {
        info.putIdom(entry, entry);
        for (IrBlock block : blocks) {
            if (block == entry) {
                continue;
            }
            IrBlock immediateDominator =
                    nearestStrictDominator(block, dominatorSets);
            info.putIdom(block, immediateDominator);
            info.addChild(immediateDominator, block);
        }
    }

    private IrBlock nearestStrictDominator(IrBlock block, Map<IrBlock, Set<IrBlock>> dominatorSets) {
        IrBlock nearest = null;
        for (IrBlock dominator : dominatorSets.get(block)) {
            if (dominator == block) {
                continue;
            }
            if (nearest == null
                    || dominatorSets.get(dominator).size() > dominatorSets.get(nearest).size()) {
                nearest = dominator;
            }
        }
        return nearest;
    }

    /**
     * 支配边界（Cooper/Harvey/Kennedy runner）：对每个有 ≥2 前驱的汇合块，
     * 从每个前驱沿 idom 链往上跑，沿途每块的支配边界都加入该汇合块，直到 idom 停下。
     */
    private void computeDominanceFrontiers(List<IrBlock> blocks, DominanceInfo info) {
        for (IrBlock joinBlock : blocks) {
            List<IrBlock> predecessors = joinBlock.getPredecessors();
            if (predecessors.size() < 2) {
                continue;
            }
            IrBlock stopAt = info.getIdom(joinBlock);
            for (IrBlock predecessor : predecessors) {
                IrBlock runner = predecessor;
                while (runner != stopAt) {
                    info.addFrontier(runner, joinBlock);
                    runner = info.getIdom(runner);
                }
            }
        }
    }
}
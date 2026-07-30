package pass;

import CLI.CompileSession;
import CLI.OptLevel;
import midend.llvm.frame.IrModule;
import pass.analysis.DominanceAnalysis;
import pass.transform.CfgNormalize;
import pass.transform.algebra.AlgebraicSimplify;
import pass.transform.CodeSinking;
import pass.transform.ConstantArgumentPropagation;
import pass.transform.DeadCodeElimination;
import pass.transform.ConstantGlobalFolding;
import pass.transform.DeadStoreElimination;
import pass.transform.FunctionInlining;
import pass.transform.FunctionMemoization;
import pass.transform.GepSplit;
import pass.transform.GlobalValueNumbering;
import pass.transform.LoopClosedSsa;
import pass.transform.LoopInvariantCodeMotion;
import pass.transform.LoopSimplify;
import pass.transform.LoopStrengthReduction;
import pass.transform.Mem2Reg;
import pass.transform.PhiSimplify;
import pass.transform.SparseConditionalConstantPropagation;

import java.util.ArrayList;
import java.util.List;

public class PassManager {
    private static IrModule module;
    private static final List<Pass> passes = new ArrayList<>();

    private PassManager() {
    }

    public static void run(CompileSession session, IrModule irModule) {
        module = irModule;
        Pass.setSession(session);
        if (session.getOptions().level() != OptLevel.O1) {
            return;
        }
        passes.clear();
        buildPipeline();
        for (Pass pass : passes) {
            Result result = pass.run();
            session.getLog().log("[Pass] " + pass.getName()
                    + (result != null && result.isValid() ? " ok" : " skipped"));
        }
    }

    private static void register(Pass pass) {
        passes.add(pass);
    }

    private static void buildPipeline() {
        register(new CfgNormalize(module));
        DominanceAnalysis dominance = new DominanceAnalysis(module);
        register(dominance);
        register(new Mem2Reg(module, dominance));
        register(new PhiSimplify(module));

        // 排在 GepSplit 之前：多维下标还在同一条 GEP 上，一步就能读出是第几个元素
        register(new ConstantGlobalFolding(module));
        register(new GepSplit(module));

        register(new SparseConditionalConstantPropagation(module));
        register(new CfgNormalize(module));
        DominanceAnalysis afterSccp = new DominanceAnalysis(module);
        register(afterSccp);

        register(new GlobalValueNumbering(module, afterSccp));
        register(new SparseConditionalConstantPropagation(module));

        register(new FunctionInlining(module));

        register(new CfgNormalize(module));
        DominanceAnalysis afterInlining = new DominanceAnalysis(module);
        register(afterInlining);
        register(new GepSplit(module));
        register(new AlgebraicSimplify(module));
        register(new GlobalValueNumbering(module, afterInlining));
        register(new SparseConditionalConstantPropagation(module));

        register(new CfgNormalize(module));
        register(new LoopSimplify(module));
        DominanceAnalysis beforeLicm = new DominanceAnalysis(module);
        register(beforeLicm);
        register(new LoopClosedSsa(module, beforeLicm));
        register(new LoopInvariantCodeMotion(module, beforeLicm));
        register(new LoopStrengthReduction(module, beforeLicm));
        register(new PhiSimplify(module));
        register(new GlobalValueNumbering(module, beforeLicm));

        register(new CodeSinking(module, beforeLicm));
        register(new DeadStoreElimination(module));
        register(new FunctionMemoization(module));
        register(new DeadCodeElimination(module));
    }
}
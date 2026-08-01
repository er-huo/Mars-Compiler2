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
import pass.transform.DeadStoreElimination;
import pass.transform.FunctionInlining;
import pass.transform.FunctionMemoization;
import pass.transform.GepSplit;
import pass.transform.GlobalLocalization;
import pass.transform.GlobalValueNumbering;
import pass.transform.LoopClosedSsa;
import pass.transform.LoopInvariantCodeMotion;
import pass.transform.LoopSimplify;
import pass.transform.LoopStrengthReduction;
import pass.transform.Mem2Reg;
import pass.transform.ScalarReplacement;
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
        // 只被 main 用到的标量全局改成局部变量，紧接着就被 Mem2Reg 提升成 SSA 值
        register(new GlobalLocalization(module));
        DominanceAnalysis dominance = new DominanceAnalysis(module);
        register(dominance);
        register(new Mem2Reg(module, dominance));
        register(new PhiSimplify(module));

        register(new GepSplit(module));

        register(new SparseConditionalConstantPropagation(module));

        // SROA 排在第一趟 SCCP **之后**：下标要先被折成常量，`a[1+2]` 才认得出是第 3 个元素。
        // 拆出来的标量 alloca 得再跑一趟 Mem2Reg 才能变成 SSA 值。
        register(new ScalarReplacement(module));
        register(new CfgNormalize(module));
        DominanceAnalysis afterSccp = new DominanceAnalysis(module);
        register(afterSccp);
        register(new Mem2Reg(module, afterSccp));
        register(new PhiSimplify(module));

        register(new GlobalValueNumbering(module, afterSccp));
        register(new SparseConditionalConstantPropagation(module));

        register(new FunctionInlining(module));

        register(new CfgNormalize(module));
        // 再来一次：内联把被调函数体搬进了 main、并删掉了空壳函数，
        // 原先"跨函数使用"的全局这时候可能已经全落在 main 里了。
        // （前提是删函数时断了引用，否则死函数的指令会永远挂在全局的 use 链上）
        register(new GlobalLocalization(module));
        DominanceAnalysis afterInlining = new DominanceAnalysis(module);
        register(afterInlining);
        register(new Mem2Reg(module, afterInlining));
        register(new PhiSimplify(module));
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
package frontend.ir;

import frontend.ast.CompUnit;
import frontend.ir.value.data.constant.Constant;

public class Visitor {
    private CompUnit compUnit;
    private IrModule irModule;

    public Visitor(CompUnit compUnit) {
        this.compUnit = compUnit;
        irModule = visit(compUnit);
    }

    private IrModule visit(CompUnit compUnit) {
        irModule = new IrModule();


        return irModule;
    }
}

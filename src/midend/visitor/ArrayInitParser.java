package midend.visitor;

import frontend.ast.Node;
import frontend.ast.decl.value.ConstInitVal;
import frontend.ast.exp.ConstExp;
import midend.llvm.constant.IrConstant;
import midend.llvm.constant.basic.IrConstantArray;
import midend.llvm.constant.basic.IrFloatValue;
import midend.llvm.constant.basic.IrIntValue;
import midend.llvm.type.IrType;
import midend.llvm.type.basic.IrFloatType;
import midend.llvm.type.basic.IrIntType;
import midend.llvm.type.derived.IrArrayType;

import java.util.ArrayList;
import java.util.List;

public class ArrayInitParser {

    public static IrConstantArray parseConstInitial(ConstInitVal constInitVal, IrArrayType irArrayType) {
        List<IrType> types = new ArrayList<>();
        List<Integer> nums = new ArrayList<>();
        IrType type = irArrayType;
        while(type instanceof IrArrayType irArrayType1) {
            types.add(type);
            nums.add(irArrayType.getSizeOf() / irArrayType.getAlignOf());
            type = irArrayType.getElementType();
        }


        IrConstantArray irConstantArray = new IrConstantArray(irArrayType);
        dfs(getConstInitValElements(constInitVal), irArrayType, 0, irConstantArray);

        return irConstantArray;
    }

    private static int dfs(ArrayList<Node> nodes, IrArrayType irArrayType, int index, IrConstantArray constantArray) {

        int num = irArrayType.getSizeOf() / irArrayType.getElementType().getSizeOf();
        int cur = 0;
        Node node;
        for (int i = index; i < nodes.size(); ) {
            node = nodes.get(i);

            if (hasElement(node) && !(irArrayType.getElementType() instanceof IrArrayType) || !hasElement(node) && irArrayType.getElementType() instanceof IrArrayType) {
                throw new RuntimeException("ArrayInitParser parse ConstInitial error!");
            }

            if (hasElement(node) && irArrayType.getElementType() instanceof IrArrayType irElementType) {
                IrConstantArray irSonArray = new IrConstantArray(irElementType);
                dfs(getConstInitValElements((ConstInitVal) node), irElementType, 0, irSonArray);
                i++;
            } else if (!hasElement(node)){
                if (irArrayType.getElementType() instanceof IrArrayType irSonArrayType) {
                    IrConstantArray irSonArray = new IrConstantArray(irSonArrayType);
                    i = dfs(nodes, irSonArrayType, i, irSonArray);
                } else {
                    int len = irArrayType.getLen();
                    int cnt = 0;
                    for (int j = i; ; j++) {
                        if (j >= nodes.size() || hasElement(nodes.get(j))) {
                            while(cnt < len) {
                                if (irArrayType.getElementType() instanceof IrIntType) {
                                   constantArray.addElement(new IrIntValue(0));
                                } else if (irArrayType.getElementType() instanceof IrFloatType) {
                                    constantArray.addElement(new IrFloatValue(0));
                                }
                                cnt++;
                            }
                            return j;
                        }

                        IrConstant irConstant = ExpComputer.computeConstExp((ConstExp) nodes.get(j));
                        constantArray.addElement(irConstant);
                        cnt++;
                        if (cnt >= len) {
                            return j;
                        }
                    }
                }
            }
        }
        return -1; // 无用
    }



    private static boolean hasElement(Node node) {
        return node.getComponents().size() > 1;
    }

    private static ArrayList<Node> getConstInitValElements(ConstInitVal constInitVal) {
        ArrayList<Node> nodes = new ArrayList<>();
        for (Node node : constInitVal.getComponents()) {
            if (node instanceof ConstExp || node instanceof ConstInitVal) {
                nodes.add(node);
            }
        }
        return nodes;
    }

}

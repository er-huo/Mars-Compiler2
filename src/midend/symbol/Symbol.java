package midend.symbol;

import midend.llvm.IrValue;
import midend.llvm.frame.IrArgument;
import midend.llvm.frame.IrFunction;
import midend.llvm.global.IrGlobalString;
import midend.llvm.global.IrGlobalValue;
import midend.llvm.global.IrGlobalVariable;
import midend.llvm.instr.memory.AllocaInst;
import midend.llvm.type.IrType;

public class Symbol {
    private IrType type;

    private IrValue address;
    private IrValue initValue = null;
    private String ident;
    private final AddressType addressType;

    private boolean isFunction = false; // 是function就不是global
    private boolean isGlobal = false;
    private boolean isStatic = false;
    private boolean isConstant = false;

    public Symbol(String ident, IrType irType, AddressType addressType) {
        this.ident = ident;
        this.type = irType;
        this.addressType = addressType;
        init();
    }

    public Symbol(String ident, IrType irType, AddressType addressType, IrValue initValue) {
        this.ident = ident;
        this.type = irType;
        this.addressType = addressType;
        init();
        setInitValue(initValue);
    }

    private void init() {
        IrValue irAddress = switch (addressType) {
            case GV -> new IrGlobalVariable(this);
            case AI -> new AllocaInst(address.getIrType());
            case GS -> new IrGlobalString(getIrType()); //todo
            case AR -> new IrArgument(this);
            case FC -> new IrFunction(this);
        };
        setAddress(irAddress);
        if (address instanceof IrGlobalValue) {
            setGlobal(true);
        }
        if (address instanceof IrFunction) {
            setFunction(true);
        }
        setAddress(irAddress);

    }

    public IrValue getAddress() {
        return address;
    }

    public AddressType getAddressType() {
        return addressType;
    }

    public IrValue getInitValue() {
        return initValue;
    }

    public String getIdent() {
        return ident;
    }

    public IrType getIrType() {
        return type;
    }

    public boolean isGlobal() {
        return isGlobal;
    }

    public boolean isFunction() {
        return isFunction;
    }

    public boolean isStatic() {
        return isStatic;
    }

    public boolean isConstant() {
        return isConstant;
    }

    public void setAddress(IrValue address) {
        this.address = address;
    }

    public void setInitValue(IrValue initValue) {
        this.initValue = initValue;
    }

    public void setIdent(String ident) {
        this.ident = ident;
    }

    public void setGlobal(boolean global) {
        isGlobal = global;
    }

    public void setStatic(boolean aStatic) {
        isStatic = aStatic;
    }

    public void setFunction(boolean function) {
        isFunction = function;
    }

    public void setConstant(boolean constant) {
        isConstant = constant;
    }


    public enum AddressType {
        GV, //GlobalVariable
        AI, //AllocaInst
        GS, //GlobalString
        AR, //IrArgument
        FC, //IrFunction
    }
}
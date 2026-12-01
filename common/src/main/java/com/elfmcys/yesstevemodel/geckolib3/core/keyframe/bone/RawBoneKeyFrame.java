package com.elfmcys.yesstevemodel.geckolib3.core.keyframe.bone;

import com.elfmcys.yesstevemodel.geckolib3.core.molang.value.IValue;
import com.elfmcys.yesstevemodel.geckolib3.core.molang.value.RotationValue;

@SuppressWarnings("FieldMayBeFinal,unused")
public class RawBoneKeyFrame {

    public double startTick;

    public EasingType easingType;

    public double preX;
    public IValue preXValue;
    public double preY;
    public IValue preYValue;
    public double preZ;
    public IValue preZValue;

    public double postX;
    public IValue postXValue;
    public double postY;
    public IValue postYValue;
    public double postZ;
    public IValue postZValue;

    public boolean contiguous = true;

    public Vector3v preValue;
    public Vector3v postValue;

    private static IValue getExpression(IValue value, boolean isRotation, boolean flip) {
        return value != null && isRotation ? new RotationValue(value, flip) : value;
    }

    private static float getConstant(double primitive, boolean isRotation, boolean flip) {
        float value = (float) primitive;
        if (isRotation) value = RotationValue.convert(value, flip);
        return Float.isNaN(value) ? 0.0f : value;
    }

    private static Vector3v point(IValue x, IValue y, IValue z, double px, double py, double pz, boolean isRotation) {
        return new Vector3v(getExpression(x, isRotation, true), getExpression(y, isRotation, true),
                getExpression(z, isRotation, false), getConstant(px, isRotation, true),
                getConstant(py, isRotation, true), getConstant(pz, isRotation, false));
    }

    public void init(boolean isRotation) {
        if (this.preValue != null) {
            return;
        }
        this.preValue = point(this.preXValue, this.preYValue, this.preZValue, this.preX, this.preY, this.preZ, isRotation);
        if (this.contiguous) {
            this.postValue = this.preValue;
        } else {
            this.postValue = point(this.postXValue, this.postYValue, this.postZValue, this.postX, this.postY, this.postZ, isRotation);
        }

        if (easingType == null) easingType = EasingType.LINEAR;
    }

    public float startTick() {
        return (float) this.startTick;
    }

    public EasingType easingType() {
        return this.easingType;
    }

    public Vector3v preValue() {
        return this.preValue;
    }

    public Vector3v postValue() {
        return this.postValue;
    }
}
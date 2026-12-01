package com.elfmcys.yesstevemodel.geckolib3.core.keyframe.bone;

import com.elfmcys.yesstevemodel.geckolib3.core.molang.value.IValue;
import com.elfmcys.yesstevemodel.molang.runtime.ExpressionEvaluator;
import org.joml.Vector3f;

public class Vector3v {

    private final IValue x;

    private final IValue y;

    private final IValue z;

    private final float constantX;
    private final float constantY;
    private final float constantZ;

    // Most keyframe points are never sampled while their model is idle.
    private Vector3f vector;

    public Vector3v(IValue x, IValue y, IValue z) {
        this(x, y, z, 0.0f, 0.0f, 0.0f);
    }

    Vector3v(IValue x, IValue y, IValue z, float constantX, float constantY, float constantZ) {
        this.x = x;
        this.y = y;
        this.z = z;

        this.constantX = constantX;
        this.constantY = constantY;
        this.constantZ = constantZ;
    }

    public Vector3f eval(ExpressionEvaluator<?> evaluator) {
        if (this.vector == null) {
            this.vector = new Vector3f();
        }
        return this.vector.set(x == null ? constantX : x.evalAsFloat(evaluator),
                y == null ? constantY : y.evalAsFloat(evaluator),
                z == null ? constantZ : z.evalAsFloat(evaluator));
    }
}
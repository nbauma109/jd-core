/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.visitor;

import org.apache.bcel.classfile.Method;
import org.apache.bcel.classfile.MethodParameter;
import org.apache.bcel.classfile.MethodParameters;
import org.jd.core.v1.model.classfile.ClassFile;
import org.jd.core.v1.model.javasyntax.AbstractJavaSyntaxVisitor;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.model.javasyntax.declaration.FormalParameters;
import org.jd.core.v1.model.javasyntax.declaration.AnnotationDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.BaseFormalParameter;
import org.jd.core.v1.model.javasyntax.declaration.BodyDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.ClassDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.ConstructorDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.EnumDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.FieldDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.FieldDeclarator;
import org.jd.core.v1.model.javasyntax.declaration.FormalParameter;
import org.jd.core.v1.model.javasyntax.declaration.InterfaceDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.LocalVariableDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.LocalVariableDeclarator;
import org.jd.core.v1.model.javasyntax.declaration.MethodDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.StaticInitializerDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.TypeDeclaration;
import org.jd.core.v1.model.javasyntax.expression.BaseExpression;
import org.jd.core.v1.model.javasyntax.expression.ConstructorInvocationExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.FieldReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.LocalVariableReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.InstanceOfExpression;
import org.jd.core.v1.model.javasyntax.expression.NewArray;
import org.jd.core.v1.model.javasyntax.expression.NewExpression;
import org.jd.core.v1.model.javasyntax.expression.ConstructorReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.NewInitializedArray;
import org.jd.core.v1.model.javasyntax.expression.CastExpression;
import org.jd.core.v1.model.javasyntax.expression.TypeReferenceDotClassExpression;
import org.jd.core.v1.model.javasyntax.expression.NoExpression;
import org.jd.core.v1.model.javasyntax.expression.ObjectTypeReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.SuperConstructorInvocationExpression;
import org.jd.core.v1.model.javasyntax.statement.BaseStatement;
import org.jd.core.v1.model.javasyntax.statement.ForEachStatement;
import org.jd.core.v1.model.javasyntax.statement.LocalVariableDeclarationStatement;
import org.jd.core.v1.model.javasyntax.statement.Statement;
import org.jd.core.v1.model.javasyntax.statement.Statements;
import org.jd.core.v1.model.javasyntax.statement.TryStatement;
import org.jd.core.v1.model.javasyntax.statement.TypeDeclarationStatement;
import org.jd.core.v1.model.javasyntax.statement.TryStatement.CatchClause;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.InnerObjectType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.WildcardSuperTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument;
import org.jd.core.v1.model.javasyntax.type.TypeArguments;
import org.jd.core.v1.model.javasyntax.type.TypeArgument;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.model.javasyntax.type.TypeParameterWithTypeBounds;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileBodyDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileConstructorDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileConstructorOrMethodDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileMemberDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileMethodDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileStaticInitializerDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileEnumDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileInterfaceDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileTypeDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileConstructorInvocationExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileFormalParameter;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileLocalVariableReferenceExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileNewExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileSuperConstructorInvocationExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable.AbstractLocalVariable;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.EnclosingMethods;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.InstanceMemberClassFinder;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.Utils;
import org.jd.core.v1.util.DefaultList;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Set;
import java.util.stream.StreamSupport;
import java.util.stream.Collectors;
import java.util.regex.Pattern;

import static org.apache.bcel.Const.ACC_STATIC;import static org.apache.bcel.Const.ACC_SYNTHETIC;
import static org.jd.core.v1.model.javasyntax.declaration.Declaration.FLAG_ANONYMOUS;

public class InitInnerClassVisitor extends AbstractJavaSyntaxVisitor {
    private static final String OUTER_THIS_PREFIX = "this$";
    private static final int MAJOR_VERSION_MANDATED_PARAMETERS = 65;
    private static final Pattern OUTER_THIS_PARAMETER_NAME = Pattern.compile("this\\$\\d+");
    private final UpdateFieldDeclarationsAndReferencesVisitor updateFieldDeclarationsAndReferencesVisitor = new UpdateFieldDeclarationsAndReferencesVisitor();
    private final DefaultList<String> syntheticInnerFieldNames = new DefaultList<>();
    private String outerTypeFieldName;
    private boolean outerInstanceParameter;
    private boolean superOuterInstanceParameter;

    @Override
    public void visit(AnnotationDeclaration declaration) {
        safeAccept(declaration.getBodyDeclaration());
    }

    @Override
    public void visit(ClassDeclaration declaration) {
        safeAccept(declaration.getBodyDeclaration());
    }

    @Override
    public void visit(EnumDeclaration declaration) {
        safeAccept(declaration.getBodyDeclaration());
    }

    @Override
    public void visit(InterfaceDeclaration declaration) {
        safeAccept(declaration.getBodyDeclaration());
    }

    @Override
    public void visit(BodyDeclaration declaration) {
        ClassFileBodyDeclaration bodyDeclaration = (ClassFileBodyDeclaration)declaration;

        // Init attributes
        outerTypeFieldName = null;
        outerInstanceParameter = false;
        superOuterInstanceParameter = false;
        syntheticInnerFieldNames.clear();
        // Visit methods
        safeAcceptListDeclaration(bodyDeclaration.getMethodDeclarations());
        // Init values
        bodyDeclaration.setOuterTypeFieldName(outerTypeFieldName);
        bodyDeclaration.setOuterInstanceParameter(outerInstanceParameter || outerTypeFieldName != null);
        bodyDeclaration.setSuperOuterInstanceParameter(superOuterInstanceParameter);

        if (!syntheticInnerFieldNames.isEmpty()) {
            bodyDeclaration.setSyntheticInnerFieldNames(new DefaultList<>(syntheticInnerFieldNames));
        }

        if (outerTypeFieldName != null || !syntheticInnerFieldNames.isEmpty()) {
            updateFieldDeclarationsAndReferencesVisitor.visit(bodyDeclaration);
        }
    }

    @Override
    public void visit(ConstructorDeclaration declaration) {
        ClassFileConstructorOrMethodDeclaration cfcd = (ClassFileConstructorOrMethodDeclaration)declaration;
        ClassFile classFile = cfcd.getClassFile();
        ClassFile outerClassFile = classFile.getOuterClassFile();
        boolean removeFirstParameter = false;
        AbstractLocalVariable storedOuterInstance = null;
        Map<AbstractLocalVariable, String> capturedNames = new LinkedHashMap<>();

        syntheticInnerFieldNames.clear();

        // Search synthetic field initialization
        if (cfcd.getStatements().isList()) {
            Iterator<Statement> iterator = cfcd.getStatements().iterator();

            Statement statement;
            while (iterator.hasNext()) {
                statement = iterator.next();

                if (statement.isExpressionStatement()) {
                    Expression expression = statement.getExpression();

                    if (expression.isSuperConstructorInvocationExpression()) {
                        // 'super(...)'
                        break;
                    }

                    if (expression.isConstructorInvocationExpression()) {
                        // 'this(...)'
                        if (outerClassFile != null && !classFile.isStatic()) {
                            // Inner non-static class --> First parameter is the synthetic outer reference
                            removeFirstParameter = true;
                        }
                        break;
                    }

                    if (expression.isBinaryOperatorExpression()) {
                        Expression e = expression.getLeftExpression();

                        if (e.isFieldReferenceExpression()) {
                            String name = e.getName();

                            if (name.startsWith(OUTER_THIS_PREFIX)) {
                                outerTypeFieldName = name;
                                removeFirstParameter = true;
                                if (expression.getRightExpression() instanceof ClassFileLocalVariableReferenceExpression outerParameter) {
                                    // The references to the outer instance parameter (the one passed to an inner superclass) are named like the field
                                    outerParameter.getLocalVariable().setName(name);
                                    storedOuterInstance = outerParameter.getLocalVariable();
                                }
                            } else if (name.startsWith("val$")) {
                                syntheticInnerFieldNames.add(name);

                                Expression value = expression.getRightExpression();
                                if (value.isLocalVariableReferenceExpression()) {
                                    capturedNames.put(((ClassFileLocalVariableReferenceExpression) value).getLocalVariable(), name.substring(4));
                                }
                            }
                        }
                    }
                }

                iterator.remove();
            }
        }

        BaseFormalParameter parameters = cfcd.getFormalParameters();

        if (!removeFirstParameter && parameters != null && outerClassFile != null && !classFile.isStatic()) {
            // javac 18+ does not store an unused outer instance in 'this$N': the parameter is still passed, named 'this$N'
            FormalParameter firstParameter = parameters.getFirst();

            if (OUTER_THIS_PARAMETER_NAME.matcher(firstParameter.getName()).matches() && firstParameter.getType() instanceof ObjectType firstParameterType
                    && firstParameterType.getInternalName().equals(outerClassFile.getInternalTypeName())
                    && !EnclosingMethods.isDeclaredInStaticMethod(classFile, outerClassFile)
                    && isMandatedOuterParameter(classFile, cfcd.getMethod())
                    && firstParameter instanceof ClassFileFormalParameter outerParameter) {
                outerInstanceParameter = true;
                removeFirstParameter = true;
                if (new ReferenceSearch(outerParameter.getLocalVariable()).isReferencedIn(cfcd.getStatements())) {
                    // The outer instance is used by the constructor (e.g. passed on to the one of an inner superclass): 'Outer.this'
                    outerTypeFieldName = outerParameter.getName();
                }
            }
        }

        // javac 22+ reads the captured parameters (not the 'val$' fields) in the constructor body
        for (Map.Entry<AbstractLocalVariable, String> captured : capturedNames.entrySet()) {
            if (!declaresParameter(parameters, captured.getValue(), removeFirstParameter)) {
                captured.getKey().setName(captured.getValue());
            }
        }

        // The Eclipse compiler passes to an anonymous class which extends an inner class the enclosing instance of the superclass before its own one
        boolean removeSuperOuterInstance = isSecondParameter(parameters, storedOuterInstance);

        superOuterInstanceParameter |= removeSuperOuterInstance;

        // Remove synthetic parameters

        if (parameters != null) {
            if (parameters.isList()) {
                List<FormalParameter> list = parameters.getList();

                // The generic signature of a constructor leaves out the synthetic parameters: those are already missing from the list
                int missing = Math.max(0, cfcd.getMethod().getArgumentTypes().length - list.size());

                if (removeFirstParameter) {
                    if (missing > 0) {
                        missing--;
                    } else {
                        // Remove outer this
                        list.remove(0);
                    }
                }

                if (removeSuperOuterInstance) {
                    list.remove(0);
                }

                int count = Math.max(0, syntheticInnerFieldNames.size() - missing);

                if (count > 0) {
                    // Remove outer local variable reference
                    int size = list.size();
                    if (size > 0 && count <= size) {
                        list.subList(size - count, size).clear();
                    }
                }
            } else if (removeFirstParameter || !syntheticInnerFieldNames.isEmpty()) {
                // Remove outer this and outer local variable reference
                cfcd.setFormalParameters(null);
            }
        }

        // Anonymous class constructor ?
        if (outerClassFile != null) {
            String outerTypeName = outerClassFile.getInternalTypeName();
            String internalTypeName = cfcd.getClassFile().getInternalTypeName();
            int min;

            if (internalTypeName.startsWith(outerTypeName + '$')) {
                min = outerTypeName.length() + 1;
            } else {
                min = internalTypeName.lastIndexOf('$') + 1;
            }

            if (Character.isDigit(internalTypeName.charAt(min))) {
                int i = internalTypeName.length();
                boolean anonymousFlag = true;

                while (--i > min) {
                    if (!Character.isDigit(internalTypeName.charAt(i))) {
                        anonymousFlag = false;
                        break;
                    }
                }

                if (anonymousFlag) {
                    // Mark anonymous class constructor
                    cfcd.setFlags(cfcd.getFlags() | FLAG_ANONYMOUS);
                    cfcd.getBodyDeclaration().setAnonymous(anonymousFlag);
                    keepCapturedParameters(cfcd);
                }
            }
        }
    }

    private static boolean isSecondParameter(BaseFormalParameter parameters, AbstractLocalVariable variable) {
        return variable != null && parameters != null && parameters.isList() && parameters.getList().size() > 1
                && ((ClassFileFormalParameter) parameters.getList().get(1)).getLocalVariable() == variable;
    }

    /**
     * The Eclipse compiler stores no 'val$' field for a variable which only the initializers of an anonymous class read: the constructor takes it as a parameter, which the
     * initializers read. The parameters which the constructor does not pass to 'super' are those variables.
     */
    private static void keepCapturedParameters(ClassFileConstructorOrMethodDeclaration cfcd) {
        BaseFormalParameter parameters = cfcd.getFormalParameters();

        if (parameters == null) {
            return;
        }

        SuperArguments superArguments = new SuperArguments();

        cfcd.getStatements().accept(superArguments);

        Map<Boolean, List<FormalParameter>> parts = StreamSupport.stream(parameters.spliterator(), false)
                .collect(Collectors.partitioningBy(parameter -> superArguments.variables.contains(((ClassFileFormalParameter) parameter).getLocalVariable())));
        List<AbstractLocalVariable> captured = parts.get(Boolean.FALSE).stream().map(parameter -> ((ClassFileFormalParameter) parameter).getLocalVariable()).toList();

        if (!captured.isEmpty()) {
            FormalParameters kept = new FormalParameters();

            kept.addAll(parts.get(Boolean.TRUE));
            cfcd.setFormalParameters(kept.isEmpty() ? null : kept);
            cfcd.getBodyDeclaration().setCapturedParameters(captured);
        }
    }

    /** The variables which the call of the constructor of the superclass reads */
    private static final class SuperArguments extends AbstractJavaSyntaxVisitor {
        private final Set<AbstractLocalVariable> variables = new HashSet<>();
        private final AbstractJavaSyntaxVisitor collector = new AbstractJavaSyntaxVisitor() {
            @Override
            public void visit(LocalVariableReferenceExpression expression) {
                variables.add(((ClassFileLocalVariableReferenceExpression) expression).getLocalVariable());
            }
        };

        @Override
        public void visit(SuperConstructorInvocationExpression expression) {
            BaseExpression arguments = expression.getParameters();

            if (arguments != null) {
                arguments.accept(collector);
            }
        }
    }

    /** The variables which the initializers of an anonymous class read are the last arguments: the parameters which read them have their names, and they are no arguments */
    private static boolean isMandatedOuterParameter(ClassFile classFile, Method constructor) {
        if (classFile.getMajorVersion() < MAJOR_VERSION_MANDATED_PARAMETERS) {
            // javac 18-20 drop the unused outer instance without describing the parameter
            return true;
        }
        // javac 21+ flags the synthetic outer-instance parameter as 'mandated' in MethodParameters
        return Arrays.stream(constructor.getAttributes())
                .filter(MethodParameters.class::isInstance)
                .map(MethodParameters.class::cast)
                .flatMap(attribute -> Arrays.stream(attribute.getParameters()))
                .findFirst()
                .map(MethodParameter::isMandated)
                .orElse(false);
    }

    /** Counts the uses of a class in a piece of syntax: instances, references to its constructor or members, casts, arrays, declarations, extends and implements */
    private static final class LocalClassUseCounter extends AbstractJavaSyntaxVisitor {
        private final String internalName;
        private int count;

        LocalClassUseCounter(String internalName) {
            this.internalName = internalName;
        }

        int getCount() {
            return count;
        }

        @Override
        public void visit(NewExpression expression) {
            count += countTypeUses(expression.getObjectType(), internalName);
            super.visit(expression);
        }

        @Override
        public void visit(ClassDeclaration declaration) {
            count += countTypeUses(declaration.getSuperType(), internalName);
            if (declaration.getInterfaces() != null) {
                for (Type interfaceType : declaration.getInterfaces()) {
                    count += countTypeUses(interfaceType, internalName);
                }
            }
            super.visit(declaration);
        }

        @Override
        public void visit(TypeParameterWithTypeBounds parameter) {
            count += countTypeUses(parameter.getTypeBounds(), internalName);
            super.visit(parameter);
        }

        @Override
        public void visit(FieldDeclaration declaration) {
            count += countTypeUses(declaration.getType(), internalName);
            super.visit(declaration);
        }

        @Override
        public void visit(FormalParameter declaration) {
            count += countTypeUses(declaration.getType(), internalName);
            super.visit(declaration);
        }

        @Override
        public void visit(MethodDeclaration declaration) {
            count += countTypeUses(declaration.getReturnedType(), internalName) + countTypeUses(declaration.getExceptionTypes(), internalName);
            super.visit(declaration);
        }

        @Override
        public void visit(ConstructorDeclaration declaration) {
            count += countTypeUses(declaration.getExceptionTypes(), internalName);
            super.visit(declaration);
        }

        @Override
        public void visit(ConstructorReferenceExpression expression) {
            count += countTypeUses(expression.getObjectType(), internalName);
        }

        @Override
        public void visit(ObjectTypeReferenceExpression expression) {
            count += countTypeUses(expression.getObjectType(), internalName);
        }

        @Override
        public void visit(TypeReferenceDotClassExpression expression) {
            if (expression.getTypeDotClass() instanceof ObjectType type && type.getInternalName().equals(internalName)) {
                count++;
            }
        }

        @Override
        public void visit(LocalVariableDeclarationStatement statement) {
            count += countTypeUses(statement.getType(), internalName);
            super.visit(statement);
        }

        /** The declaration of a 'for' statement is no statement: 'for (Local item = null; ...)' */
        @Override
        public void visit(LocalVariableDeclaration declaration) {
            count += countTypeUses(declaration.getType(), internalName);
            super.visit(declaration);
        }

        /** The resource of a 'try' is no declaration: 'try (Local resource = ...)' */
        @Override
        public void visit(TryStatement.Resource resource) {
            count += countTypeUses(resource.getType(), internalName);
            super.visit(resource);
        }

        @Override
        public void visit(CastExpression expression) {
            count += countTypeUses(expression.getType(), internalName);
            super.visit(expression);
        }

        @Override
        public void visit(InstanceOfExpression expression) {
            count += countTypeUses(expression.getInstanceOfType(), internalName);
            super.visit(expression);
        }

        @Override
        public void visit(CatchClause statement) {
            count += countTypeUses(statement.getType(), internalName);
            if (statement.getOtherTypes() != null) {
                for (ObjectType otherType : statement.getOtherTypes()) {
                    count += countTypeUses(otherType, internalName);
                }
            }
            super.visit(statement);
        }

        @Override
        public void visit(ForEachStatement statement) {
            count += countTypeUses(statement.getType(), internalName);
            super.visit(statement);
        }

        @Override
        public void visit(NewArray expression) {
            count += countTypeUses(expression.getType(), internalName);
            super.visit(expression);
        }

        @Override
        public void visit(NewInitializedArray expression) {
            count += countTypeUses(expression.getType(), internalName);
            super.visit(expression);
        }

        /** The uses of the class in a type, in its type arguments too (List&lt;Local&gt;, ? extends Local) */
        private static int countTypeUses(Object type, String internalName) {
            if (type instanceof ObjectType objectType) {
                return countObjectTypeUses(objectType, internalName);
            }
            if (type instanceof BaseType types && types.isList()) {
                int count = 0;

                for (Type member : types) {
                    count += countTypeUses(member, internalName);
                }
                return count;
            }
            if (type instanceof WildcardExtendsTypeArgument extending) {
                return countTypeUses(extending.type(), internalName);
            }
            return type instanceof WildcardSuperTypeArgument supering ? countTypeUses(supering.type(), internalName) : 0;
        }

        private static int countObjectTypeUses(ObjectType objectType, String internalName) {
            int count = objectType.getInternalName().equals(internalName) ? 1 : 0;

            if (objectType instanceof InnerObjectType innerType && innerType.getOuterType() != null) {
                // 'Outer<Local>.Inner': the type arguments of the enclosing type are not those of this one
                count += countTypeUses(innerType.getOuterType(), internalName);
            }

            if (objectType.getTypeArguments() instanceof TypeArguments arguments) {
                for (TypeArgument argument : arguments) {
                    count += countTypeUses(argument, internalName);
                }
                return count;
            }
            return count + countTypeUses(objectType.getTypeArguments(), internalName);
        }
    }

    /** A synthetic outer-instance parameter is only null-checked, never read: a read means a real parameter. */
    private static final class ReferenceSearch extends AbstractJavaSyntaxVisitor {
        private final AbstractLocalVariable variable;
        private boolean referenced;

        private ReferenceSearch(AbstractLocalVariable variable) {
            this.variable = variable;
        }

        private boolean isReferencedIn(BaseStatement statements) {
            safeAccept(statements);
            return referenced;
        }

        @Override
        public void visit(LocalVariableReferenceExpression expression) {
            referenced |= ((ClassFileLocalVariableReferenceExpression) expression).getLocalVariable() == variable;
        }
    }

    private static boolean declaresParameter(BaseFormalParameter parameters, String name, boolean skipFirst) {
        boolean first = true;
        for (FormalParameter parameter : parameters) {
            if ((!first || !skipFirst) && name.equals(parameter.getName())) {
                return true;
            }
            first = false;
        }
        return false;
    }

    @Override
    public void visit(MethodDeclaration declaration) {}
    @Override
    public void visit(StaticInitializerDeclaration declaration) {}

    protected class UpdateFieldDeclarationsAndReferencesVisitor extends AbstractUpdateExpressionVisitor {
        private ClassFileBodyDeclaration bodyDeclaration;
        private boolean syntheticField;

        @Override
        public void visit(BodyDeclaration declaration) {
            ClassFileBodyDeclaration previous = bodyDeclaration;
            bodyDeclaration = (ClassFileBodyDeclaration)declaration;
            try {
                safeAcceptListDeclaration(bodyDeclaration.getFieldDeclarations());
                safeAcceptListDeclaration(bodyDeclaration.getMethodDeclarations());
            } finally {
                bodyDeclaration = previous;
            }
        }

        @Override
        public void visit(FieldDeclaration declaration) {
            syntheticField = false;
            declaration.getFieldDeclarators().accept(this);

            if (syntheticField) {
                declaration.setFlags(declaration.getFlags()|ACC_SYNTHETIC);
            }
        }

        @Override
        public void visit(FieldDeclarator declarator) {
            String name = declarator.getName();

            if (name.equals(outerTypeFieldName) || syntheticInnerFieldNames.contains(name)) {
                syntheticField = true;
            }
        }

        @Override
        public void visit(StaticInitializerDeclaration declaration) {}

        @Override
        public void visit(MethodDeclaration declaration) {
            safeAccept(declaration.getStatements());
        }

        @Override
        public void visit(NewExpression expression) {
            if (expression.getParameters() != null) {
                expression.setParameters(updateBaseExpression(expression.getParameters()));
                expression.getParameters().accept(this);
            }
            safeAccept(expression.getBodyDeclaration());
        }

        /** @return the type of the outer instance which a reference to a 'this$N' field stands for, null if it is not one */
        private ObjectType outerInstanceType(FieldReferenceExpression expression) {
            if (!expression.getName().startsWith(OUTER_THIS_PREFIX)) {
                return null;
            }
            if (expression.getInternalTypeName().equals(bodyDeclaration.getInternalTypeName())) {
                return expression.getName().equals(outerTypeFieldName) ? (ObjectType)expression.getType() : null;
            }

            ClassFileTypeDeclaration typeDeclaration = bodyDeclaration.getInnerTypeDeclaration(expression.getInternalTypeName());

            if (typeDeclaration != null && typeDeclaration.isClassDeclaration()) {
                ClassFileBodyDeclaration cfbd = (ClassFileBodyDeclaration) typeDeclaration.getBodyDeclaration();
                ObjectType objectType = (ObjectType)expression.getType();

                if (cfbd.getOuterBodyDeclaration().getInternalTypeName().equals(objectType.getInternalName())) {
                    return objectType;
                }
            }
            return null;
        }

        @Override
        public void visit(FieldReferenceExpression expression) {
            if (expression.getName().startsWith(OUTER_THIS_PREFIX)) {
                ObjectType objectType = outerInstanceType(expression);

                if (objectType != null) {
                    Expression exp = expression.getExpression() == null ? expression : expression.getExpression();
                    expression.setExpression(new ObjectTypeReferenceExpression(exp.getLineNumber(), objectType.createType(null)));
                    expression.setName("this");
                }
            } else if (expression.getName().startsWith("val$")) {
                expression.setName(expression.getName().substring(4));
                expression.setExpression(null);
            } else {
                super.visit(expression);
            }
        }

        @Override
        protected Expression updateExpression(Expression expression) {
            if (expression instanceof FieldReferenceExpression fre) {
                ObjectType outerType = outerInstanceType(fre);

                // An anonymous class has no name to qualify 'this' with: its members are then used unqualified
                if (outerType != null && outerType.getName() == null) {
                    return NoExpression.NO_EXPRESSION;
                }
            }
            if (expression.isLocalVariableReferenceExpression() && expression.getName() != null && expression.getName().equals(outerTypeFieldName) && expression.getType().isObjectType()) {
                ObjectType objectType = (ObjectType)expression.getType();
                if (bodyDeclaration.getOuterBodyDeclaration() != null && bodyDeclaration.getOuterBodyDeclaration().getInternalTypeName().equals(objectType.getInternalName())) {
                    return new FieldReferenceExpression(objectType, new ObjectTypeReferenceExpression(expression.getLineNumber(), objectType.createType(null)), objectType.getInternalName(), "this", objectType.getDescriptor());
                }
            }

            return expression;
        }
    }

    public static class UpdateNewExpressionVisitor extends AbstractJavaSyntaxVisitor {
        private final TypeMaker typeMaker;
        private final InstanceMemberClassFinder instanceMemberClassFinder;
        private ClassFileBodyDeclaration bodyDeclaration;
        private ClassFile classFile;
        private final Map<String, String> finalLocalVariableNameMap = new HashMap<>();
        private final DefaultList<ClassFileTypeDeclaration> localClassDeclarations = new DefaultList<>();
        private final Set<NewExpression> newExpressions = new HashSet<>();
        private int lineNumber;

        public UpdateNewExpressionVisitor(TypeMaker typeMaker) {
            this(typeMaker, null);
        }

        public UpdateNewExpressionVisitor(TypeMaker typeMaker, Loader loader) {
            this.typeMaker = typeMaker;
            this.instanceMemberClassFinder = loader == null ? null : new InstanceMemberClassFinder(loader);
        }

        @Override
        public void visit(BodyDeclaration declaration) {
            bodyDeclaration = (ClassFileBodyDeclaration)declaration;

            // The methods of the lambdas come after the method which declares the lambda ('<clinit>' is written after them): an instance of a
            // local class in a lambda is seen from the method which holds the class, which declares it
            List<ClassFileConstructorOrMethodDeclaration> methods = bodyDeclaration.getMethodDeclarations();

            if (methods != null) {
                safeAcceptListDeclaration(methods.stream().filter(method -> !isLambdaMethod(method)).toList());
                safeAcceptListDeclaration(methods.stream().filter(UpdateNewExpressionVisitor::isLambdaMethod).toList());
            }
        }

        private static boolean isLambdaMethod(ClassFileConstructorOrMethodDeclaration method) {
            return method.getMethod().isSynthetic() && method.getMethod().getName().startsWith("lambda$");
        }

        @Override
        public void visit(ConstructorDeclaration declaration) {
            classFile = ((ClassFileConstructorOrMethodDeclaration)declaration).getClassFile();
            finalLocalVariableNameMap.clear();
            localClassDeclarations.clear();

            safeAccept(declaration.getStatements());

            if (! finalLocalVariableNameMap.isEmpty()) {
                UpdateParametersAndLocalVariablesVisitor visitor = new UpdateParametersAndLocalVariablesVisitor();

                declaration.getStatements().accept(visitor);

                if (declaration.getFormalParameters() != null) {
                    declaration.getFormalParameters().accept(visitor);
                }
            }

            if (! localClassDeclarations.isEmpty()) {
                localClassDeclarations.sort(Comparator.comparing(ClassFileMemberDeclaration::getFirstLineNumber));
                declaration.accept(new AddLocalClassDeclarationVisitor());
            }
        }

        @Override
        public void visit(MethodDeclaration declaration) {
            finalLocalVariableNameMap.clear();
            localClassDeclarations.clear();
            safeAccept(declaration.getStatements());

            if (! finalLocalVariableNameMap.isEmpty()) {
                UpdateParametersAndLocalVariablesVisitor visitor = new UpdateParametersAndLocalVariablesVisitor();

                declaration.getStatements().accept(visitor);

                if (declaration.getFormalParameters() != null) {
                    declaration.getFormalParameters().accept(visitor);
                }
            }

            if (! localClassDeclarations.isEmpty()) {
                localClassDeclarations.sort(Comparator.comparing(ClassFileMemberDeclaration::getFirstLineNumber));
                declaration.accept(new AddLocalClassDeclarationVisitor());
            }
        }

        @Override
        public void visit(StaticInitializerDeclaration declaration) {
            finalLocalVariableNameMap.clear();
            localClassDeclarations.clear();
            safeAccept(declaration.getStatements());

            if (! finalLocalVariableNameMap.isEmpty()) {
                declaration.getStatements().accept(new UpdateParametersAndLocalVariablesVisitor());
            }

            if (! localClassDeclarations.isEmpty()) {
                localClassDeclarations.sort(Comparator.comparing(ClassFileMemberDeclaration::getFirstLineNumber));
                declaration.accept(new AddLocalClassDeclarationVisitor());
            }
        }

        @Override
        public void visit(Statements list) {
            if (!list.isEmpty()) {
                ListIterator<Statement> iterator = list.listIterator();

                Statement s;
                while (iterator.hasNext()) {
                    //iterator.next().accept(this);
                    s = iterator.next();
                    s.accept(this);

                    if (lineNumber == Expression.UNKNOWN_LINE_NUMBER && !localClassDeclarations.isEmpty()) {
                        iterator.previous();

                        for (ClassFileTypeDeclaration typeDeclaration : localClassDeclarations) {
                            iterator.add(new TypeDeclarationStatement((TypeDeclaration) typeDeclaration));
                        }

                        localClassDeclarations.clear();
                        iterator.next();
                    }
                }
            }
        }

        @Override
        public void visit(TypeReferenceDotClassExpression expression) {
            if (expression.getTypeDotClass() instanceof ObjectType type) {
                declareLocalClassOfType(type);
            }
        }

        /** A local enum, record or interface is never created with 'new': its uses are static references ('Local.CONSTANT') and declarations */
        @Override
        public void visit(ObjectTypeReferenceExpression expression) {
            declareLocalTypeWithoutInstances(expression.getObjectType());
        }

        @Override
        public void visit(LocalVariableDeclarationStatement statement) {
            if (statement.getType() instanceof ObjectType type) {
                declareLocalTypeWithoutInstances(type);
            }
            super.visit(statement);
        }

        /** A local class which is only used as the superclass of an anonymous class or as a class literal is still to be declared */
        private void declareLocalClassOfType(ObjectType type) {
            if (type.getQualifiedName() == null && type.getName() != null && enclosingBodyDeclaration(type.getInternalName()) == null) {
                ClassFileTypeDeclaration cftd = bodyDeclaration.getInnerTypeDeclaration(type.getInternalName());

                if (cftd != null) {
                    declareLocalClass(cftd, type.getInternalName());
                }
            }
        }

        /** A local enum or interface has no instance created by 'new': the first use declares it (a local class or record is declared where it is created) */
        private void declareLocalTypeWithoutInstances(ObjectType type) {
            ClassFileTypeDeclaration cftd = bodyDeclaration.getInnerTypeDeclaration(type.getInternalName());

            if (cftd instanceof ClassFileEnumDeclaration || cftd instanceof ClassFileInterfaceDeclaration) {
                declareLocalClassOfType(type);
            }
        }

        private void declareLocalClass(ClassFileTypeDeclaration cftd, String internalName) {
            // A local enum, record or interface is implicitly static: no explicit modifier
            cftd.setFlags(cftd.getFlags() & ~(ACC_SYNTHETIC | ACC_STATIC));
            localClassDeclarations.add(cftd);
            bodyDeclaration.removeInnerType(internalName);
        }

        @Override
        public void visit(NewExpression expression) {
            if (newExpressions.add(expression)) {
                ClassFileNewExpression ne = (ClassFileNewExpression)expression;
                ClassFileBodyDeclaration cfbd = null;

                if (ne.getBodyDeclaration() == null) {
                    ObjectType type = ne.getObjectType();
                    String internalName = type.getInternalName();
                    if (ne.getQualifier() != null && instanceMemberClassFinder != null && instanceMemberClassFinder.isKnownNotInstanceMemberClass(internalName)) {
                        // The receiver of a bound method reference passed to the constructor of a static class is no outer instance
                        ne.setQualifier(null);
                    }
                    // A local class which creates instances of itself (or of an enclosing local class) does not declare itself again
                    ClassFileBodyDeclaration enclosing = enclosingBodyDeclaration(internalName);
                    ClassFileTypeDeclaration typeDeclaration = enclosing == null ? bodyDeclaration.getInnerTypeDeclaration(internalName) : null;

                    if (enclosing != null) {
                        cfbd = enclosing;
                    } else if (typeDeclaration != null && typeDeclaration.isClassDeclaration()) {
                        cfbd = (ClassFileBodyDeclaration) typeDeclaration.getBodyDeclaration();

                        if (type.getQualifiedName() == null && type.getName() != null) {
                            // Local class
                            declareLocalClass(typeDeclaration, internalName);
                            lineNumber = ne.getLineNumber();
                        }
                    }
                } else {
                    // Anonymous class (which may extend a local class)
                    cfbd = (ClassFileBodyDeclaration) ne.getBodyDeclaration();
                    declareLocalClassOfType(ne.getObjectType());
                }

                if (cfbd == null && ne.getBodyDeclaration() == null) {
                    removeImplicitOuterInstance(ne);
                }

                if (cfbd != null) {
                    BaseExpression parameters = ne.getParameters();
                    BaseType parameterTypes = ne.getParameterTypes();

                    if (parameters != null) {
                        // Remove synthetic parameters
                        DefaultList<String> syntheticInnerFieldNames = cfbd.getSyntheticInnerFieldNames();

                        if (parameters.isList()) {
                            DefaultList<Expression> list = parameters.getList();
                            DefaultList<Type> types = parameterTypes.getList();

                            if (cfbd.hasSuperOuterInstanceParameter()) {
                                // The enclosing instance of the superclass: 'this', or the qualifier of the creation
                                list.removeFirst();
                                types.removeFirst();
                            }

                            if (cfbd.hasOuterInstanceParameter()) {
                                // Remove outer this
                                list.removeFirst();
                                types.removeFirst();
                            }

                            if (syntheticInnerFieldNames != null) {
                                // Remove outer local variable reference
                                int size = list.size();
                                int count = syntheticInnerFieldNames.size();
                                List<Expression> lastParameters = list.subList(size - count, size);
                                Iterator<Expression> parameterIterator = lastParameters.iterator();
                                Iterator<String> syntheticInnerFieldNameIterator = syntheticInnerFieldNames.iterator();

                                Expression param;
                                String syntheticInnerFieldName;
                                while (parameterIterator.hasNext()) {
                                    param = parameterIterator.next();
                                    syntheticInnerFieldName = syntheticInnerFieldNameIterator.next();

                                    if (param.isCastExpression()) {
                                        param = param.getExpression();
                                    }

                                    if (param.isLocalVariableReferenceExpression()) {
                                        AbstractLocalVariable lv = ((ClassFileLocalVariableReferenceExpression) param).getLocalVariable();
                                        String localVariableName = syntheticInnerFieldName.substring(4);
                                        finalLocalVariableNameMap.put(lv.getName(), localVariableName);
                                    }
                                }

                                lastParameters.clear();
                                types.subList(size - count, size).clear();
                            }
                        } else if (cfbd.hasOuterInstanceParameter()) {
                            // Remove outer this
                            ne.setParameters(null);
                            ne.setParameterTypes(null);
                        } else if (syntheticInnerFieldNames != null) {
                            // Remove outer local variable reference
                            Expression param = parameters.getFirst();

                            if (param.isCastExpression()) {
                                param = param.getExpression();
                            }

                            if (param.isLocalVariableReferenceExpression()) {
                                AbstractLocalVariable lv = ((ClassFileLocalVariableReferenceExpression) param).getLocalVariable();
                                String localVariableName = syntheticInnerFieldNames.getFirst().substring(4);
                                finalLocalVariableNameMap.put(lv.getName(), localVariableName);
                                ne.setParameters(null);
                                ne.setParameterTypes(null);
                            }
                        }

                        removeCapturedArguments(ne, cfbd.getCapturedParameters());

                        // Is the last parameter synthetic ?
                        parameters = ne.getParameters();

                        if (!Utils.isEmpty(parameters) && parameters.getLast().isNullExpression()) {
                            parameterTypes = ne.getParameterTypes();

                            if (parameterTypes.getLast().getName() == null || isSyntheticConstructor(cfbd, ne.getDescriptor())) {
                                // Yes. Remove it.
                                if (parameters.isList()) {
                                    parameters.getList().removeLast();
                                    parameterTypes.getList().removeLast();
                                } else {
                                    ne.setParameters(null);
                                    ne.setParameterTypes(null);
                                }
                            }
                        }
                    }
                }
            }

            safeAccept(expression.getParameters());
        }

        private void removeCapturedArguments(ClassFileNewExpression ne, List<AbstractLocalVariable> captured) {
            BaseExpression parameters = ne.getParameters();

            if (captured == null) {
                return;
            }

            List<Expression> arguments = parameters.isList() ? parameters.getList() : List.of(parameters.getFirst());
            int first = arguments.size() - captured.size();

            for (int i = 0; i < captured.size(); i++) {
                Expression argument = arguments.get(first + i);

                if (argument.isLocalVariableReferenceExpression()) {
                    captured.get(i).setName(argument.getName());
                }
            }
            if (parameters.isList()) {
                int size = arguments.size();

                arguments.subList(first, size).clear();
                ne.getParameterTypes().getList().subList(first, size).clear();
            } else {
                ne.setParameters(null);
                ne.setParameterTypes(null);
            }
        }

        /**
         * 'new Inner(this, ...)' of an inner class which is declared elsewhere: the outer instance is implicit when it is 'this'
         * (the declaration of the class would tell, but it is not part of the decompiled type).
         */
        private void removeImplicitOuterInstance(ClassFileNewExpression ne) {
            BaseExpression parameters = ne.getParameters();
            BaseType parameterTypes = ne.getParameterTypes();

            if (instanceMemberClassFinder == null || !(ne.getObjectType() instanceof InnerObjectType innerType) || innerType.getOuterType() == null
                    || Utils.isEmpty(parameters) || (!parameters.getFirst().isThisExpression() && (parameters.getFirst() != ne.getQualifier()))
                    || !(parameterTypes.getFirst() instanceof ObjectType first)
                    || !first.getInternalName().equals(innerType.getOuterType().getInternalName())
                    // (an argument which is the qualifier is the outer instance whatever the class is: 'outer.new Inner(outer)' is wrong)
                    || parameters.getFirst() != ne.getQualifier() && !instanceMemberClassFinder.isInstanceMemberClass(innerType.getInternalName())) {
                return;
            }
            if (parameters.isList()) {
                parameters.getList().removeFirst();
                parameterTypes.getList().removeFirst();
            } else {
                ne.setParameters(null);
                ne.setParameterTypes(null);
            }
        }

        /** The access constructor generated for a private constructor takes one more parameter, whose type may be any class */
        private boolean isSyntheticConstructor(ClassFileBodyDeclaration body, String descriptor) {
            if (body.getMethodDeclarations() != null) {
                for (ClassFileConstructorOrMethodDeclaration member : body.getMethodDeclarations()) {
                    if (member instanceof ClassFileConstructorDeclaration constructor && (constructor.getFlags() & ACC_SYNTHETIC) != 0
                            && constructor.getMethod().getSignature().equals(descriptor)) {
                        return true;
                    }
                }
            }
            return false;
        }

        /** A static nested class has no outer instance, even if the type of its first parameter is its outer class (Monitor.Guard(Monitor)) */
        private boolean isInstanceMemberClass(String internalName) {
            return instanceMemberClassFinder == null || instanceMemberClassFinder.isInstanceMemberClass(internalName);
        }

        private ClassFileBodyDeclaration enclosingBodyDeclaration(String internalName) {
            for (ClassFileBodyDeclaration bd = bodyDeclaration; bd != null; bd = bd.getOuterBodyDeclaration()) {
                if (bd.getInternalTypeName().equals(internalName)) {
                    return bd;
                }
            }
            return null;
        }

        @Override
        public void visit(SuperConstructorInvocationExpression expression) {
            ClassFileSuperConstructorInvocationExpression scie = (ClassFileSuperConstructorInvocationExpression)expression;
            BaseExpression parameters = scie.getParameters();

            if (!Utils.isEmpty(parameters)) {
                // Remove outer 'this' reference parameter
                Type firstParameterType = parameters.getFirst().getType();

                if (firstParameterType.isObjectType() && !classFile.isStatic() && bodyDeclaration.hasOuterInstanceParameter()) {
                    TypeMaker.TypeTypes superTypeTypes = typeMaker.makeTypeTypes(classFile.getSuperTypeName());

                    if (superTypeTypes != null && superTypeTypes.getThisType().isInnerObjectType()
                            && (enclosingBodyDeclaration(((ObjectType) firstParameterType).getInternalName()) != null
                                    || typeMaker.isRawTypeAssignable(superTypeTypes.getThisType().getOuterType(), (ObjectType)firstParameterType))
                            && isInstanceMemberClass(classFile.getSuperTypeName())) {
                        scie.setParameters(removeFirstItem(parameters));
                        scie.setParameterTypes(removeFirstItem(scie.getParameterTypes()));
                    }
                }

                // Remove last synthetic parameter
                expression.setParameters(removeLastSyntheticParameter(scie.getParameters(), scie.getParameterTypes()));
            }

            // the arguments may create instances through a synthetic constructor: 'super(new Inner(a, b, null))'
            safeAccept(expression.getParameters());
        }

        @Override
        public void visit(ConstructorInvocationExpression expression) {
            ClassFileConstructorInvocationExpression cie = (ClassFileConstructorInvocationExpression)expression;
            BaseExpression parameters = cie.getParameters();

            if (!Utils.isEmpty(parameters)) {
                // Remove outer this reference parameter
                if (bodyDeclaration.hasOuterInstanceParameter()) {
                    cie.setParameters(removeFirstItem(parameters));
                    cie.setParameterTypes(removeFirstItem(cie.getParameterTypes()));
                }

                // Remove last synthetic parameter
                cie.setParameters(removeLastSyntheticParameter(cie.getParameters(), cie.getParameterTypes()));
            }

            safeAccept(parameters);
        }

        protected BaseExpression removeFirstItem(BaseExpression parameters) {
            if (parameters.isList()) {
                parameters.getList().removeFirst();
            } else {
                parameters = null;
            }

            return parameters;
        }

        protected BaseType removeFirstItem(BaseType types) {
            if (types.isList()) {
                types.getList().removeFirst();
            } else {
                types = null;
            }

            return types;
        }

        protected BaseExpression removeLastSyntheticParameter(BaseExpression parameters, BaseType parameterTypes) {
            // Is the last parameter synthetic ?
            if (!Utils.isEmpty(parameters) && parameters.getLast().isNullExpression() && parameterTypes.getLast().getName() == null) {
                // Yes. Remove it.
                if (parameters.isList()) {
                    parameters.getList().removeLast();
                } else {
                    parameters = null;
                }
            }

            return parameters;
        }

        protected class UpdateParametersAndLocalVariablesVisitor extends AbstractJavaSyntaxVisitor {
            private boolean fina1;

            @Override
            public void visit(FormalParameter declaration) {
                if (finalLocalVariableNameMap.containsKey(declaration.getName())) {
                    declaration.setFinal(true);
                    declaration.setName(finalLocalVariableNameMap.get(declaration.getName()));
                }
            }

            @Override
            public void visit(CatchClause statement) {
                if (finalLocalVariableNameMap.containsKey(statement.getName())) {
                    statement.setFinal(true);
                }
                super.visit(statement);
            }

            @Override
            public void visit(ForEachStatement statement) {
                if (finalLocalVariableNameMap.containsKey(statement.getName())) {
                    statement.setFinal(true);
                }
                super.visit(statement);
            }

            @Override
            public void visit(LocalVariableDeclarationStatement statement) {
                fina1 = false;
                statement.getLocalVariableDeclarators().accept(this);
                statement.setFinal(fina1);
            }

            @Override
            public void visit(LocalVariableDeclaration declaration) {
                fina1 = false;
                declaration.getLocalVariableDeclarators().accept(this);
                declaration.setFinal(fina1);
            }

            @Override
            public void visit(LocalVariableDeclarator declarator) {
                if (finalLocalVariableNameMap.containsKey(declarator.getName())) {
                    fina1 = true;
                    declarator.setName(finalLocalVariableNameMap.get(declarator.getName()));
                }
            }
        }

        protected class AddLocalClassDeclarationVisitor extends AbstractJavaSyntaxVisitor {
            private final SearchFirstLineNumberVisitor searchFirstLineNumberVisitor = new SearchFirstLineNumberVisitor();
            private int firstLineNumber = Expression.UNKNOWN_LINE_NUMBER;

            @Override
            public void visit(ConstructorDeclaration declaration) {
                ClassFileConstructorDeclaration cfcd = (ClassFileConstructorDeclaration)declaration;
                cfcd.setStatements(addLocalClassDeclarations(cfcd.getStatements()));
            }

            @Override
            public void visit(MethodDeclaration declaration) {
                ClassFileMethodDeclaration cfmd = (ClassFileMethodDeclaration)declaration;
                cfmd.setStatements(addLocalClassDeclarations(cfmd.getStatements()));
            }

            @Override
            public void visit(StaticInitializerDeclaration declaration) {
                ClassFileStaticInitializerDeclaration cfsid = (ClassFileStaticInitializerDeclaration)declaration;
                cfsid.setStatements(addLocalClassDeclarations(cfsid.getStatements()));
            }

            protected BaseStatement addLocalClassDeclarations(BaseStatement statements) {
                if (!localClassDeclarations.isEmpty()) {
                    if (statements.isStatements()) {
                        placeInNestedStatements((Statements) statements);
                        statements.accept(this);
                    } else {
                        ClassFileTypeDeclaration declaration = localClassDeclarations.get(0);

                        searchFirstLineNumberVisitor.init();
                        statements.accept(searchFirstLineNumberVisitor);

                        if (searchFirstLineNumberVisitor.getLineNumber() != -1) {
                            firstLineNumber = searchFirstLineNumberVisitor.getLineNumber();
                        }

                        if (declaration.getFirstLineNumber() <= firstLineNumber) {
                            Statements list = new Statements();
                            Iterator<ClassFileTypeDeclaration> declarationIterator = localClassDeclarations.iterator();

                            list.add(new TypeDeclarationStatement((TypeDeclaration) declaration));
                            declarationIterator.next();
                            declarationIterator.remove();

                            while (declarationIterator.hasNext() && (declaration = declarationIterator.next()).getFirstLineNumber() <= firstLineNumber) {
                                list.add(new TypeDeclarationStatement((TypeDeclaration) declaration));
                                declarationIterator.remove();
                            }

                            if (statements.isList()) {
                                list.addAll(statements.getList());
                            } else {
                                list.add(statements.getFirst());
                            }
                            statements = list;
                        } else {
                            statements.accept(this);
                        }
                    }
                }

                return statements;
            }

            /** A local class is declared in the innermost block which holds all its uses (it may capture the variables of that block) */
            private void placeInNestedStatements(Statements root) {
                for (ClassFileTypeDeclaration declaration : new ArrayList<>(localClassDeclarations)) {
                    String internalName = declaration.getInternalTypeName();

                    if (isUsedByOtherPendingDeclaration(declaration)) {
                        continue;
                    }
                    Statements current = root;
                    Statements target = null;
                    Statement user = null;
                    List<Statement> users = usersOf(current, internalName);

                    while (users.size() == 1) {
                        user = users.get(0);
                        Statements next = nestedStatements(user).stream().filter(list -> countUses(list, internalName) > 0).findFirst().orElse(null);

                        if (next == null || countUses(user, internalName) != countUses(next, internalName)) {
                            target = current;
                            break;
                        }
                        current = next;
                        target = current;
                        users = usersOf(current, internalName);
                    }
                    if (users.size() > 1) {
                        // several uses in the selected block: the declaration goes before the first
                        user = users.get(0);
                    }
                    if (target != null && target != root && target.contains(user)) {
                        target.add(target.indexOf(user), new TypeDeclarationStatement((TypeDeclaration) declaration));
                        localClassDeclarations.remove(declaration);
                    }
                }
            }

            /** A pending declaration is placed later, wherever its own uses are: the class it needs must stay visible to all (superclass, interfaces, body) */
            private boolean isUsedByOtherPendingDeclaration(ClassFileTypeDeclaration declaration) {
                return localClassDeclarations.stream()
                        .anyMatch(other -> other != declaration && countUses(new TypeDeclarationStatement((TypeDeclaration) other), declaration.getInternalTypeName()) > 0);
            }

            private List<Statement> usersOf(Statements list, String internalName) {
                return list.stream().filter(statement -> countUses(statement, internalName) > 0).toList();
            }

            private int countUses(Object syntax, String internalName) {
                LocalClassUseCounter counter = new LocalClassUseCounter(internalName);

                if (syntax instanceof Statement statement) {
                    statement.accept(counter);
                } else if (syntax instanceof Statements list) {
                    list.accept(counter);
                }
                return counter.getCount();
            }

            private List<Statements> nestedStatements(Statement statement) {
                List<Statements> lists = new ArrayList<>();
                AbstractJavaSyntaxVisitor finder = new AbstractJavaSyntaxVisitor() {
                    @Override
                    public void visit(Statements list) {
                        lists.add(list);
                    }
                };
                statement.accept(finder);
                return lists;
            }

            @Override
            public void visit(Statements list) {
                if (!localClassDeclarations.isEmpty() && !list.isEmpty()) {
                    ListIterator<Statement> statementIterator = list.listIterator();
                    Iterator<ClassFileTypeDeclaration> declarationIterator = localClassDeclarations.iterator();
                    ClassFileTypeDeclaration declaration = declarationIterator.next();

                    Statement statement;
                    while (statementIterator.hasNext()) {
                        statement = statementIterator.next();

                        searchFirstLineNumberVisitor.init();
                        statement.accept(searchFirstLineNumberVisitor);

                        if (searchFirstLineNumberVisitor.getLineNumber() != -1) {
                            firstLineNumber = searchFirstLineNumberVisitor.getLineNumber();
                        }

                        while (declaration.getFirstLineNumber() <= firstLineNumber) {
                            statementIterator.previous();
                            statementIterator.add(new TypeDeclarationStatement((TypeDeclaration) declaration));
                            statementIterator.next();
                            declarationIterator.remove();

                            if (!declarationIterator.hasNext()) {
                                return;
                            }

                            declaration = declarationIterator.next();
                        }
                    }
                }
            }
        }
    }
}

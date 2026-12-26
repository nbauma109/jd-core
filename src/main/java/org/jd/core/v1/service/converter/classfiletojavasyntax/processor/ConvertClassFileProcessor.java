/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.processor;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.Map;
import java.util.stream.Stream;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.AnnotationDefault;
import org.apache.bcel.classfile.AnnotationEntry;
import org.apache.bcel.classfile.Annotations;
import org.apache.bcel.classfile.ClassParser;
import org.apache.bcel.classfile.Code;
import org.apache.bcel.classfile.Constant;
import org.apache.bcel.classfile.ConstantDouble;
import org.apache.bcel.classfile.ConstantFloat;
import org.apache.bcel.classfile.ConstantInteger;
import org.apache.bcel.classfile.ConstantLong;
import org.apache.bcel.classfile.ConstantPool;
import org.apache.bcel.classfile.ConstantString;
import org.apache.bcel.classfile.ConstantValue;
import org.apache.bcel.classfile.Field;
import org.apache.bcel.classfile.FieldOrMethod;
import org.apache.bcel.classfile.InnerClasses;
import org.apache.bcel.classfile.JavaClass;
import org.apache.bcel.classfile.LineNumberTable;
import org.apache.bcel.classfile.Method;
import org.apache.bcel.classfile.Module;
import org.apache.bcel.classfile.ModuleExports;
import org.apache.bcel.classfile.ModuleOpens;
import org.apache.bcel.classfile.ModuleProvides;
import org.apache.bcel.classfile.ModuleRequires;
import org.apache.bcel.classfile.PermittedSubclasses;
import org.apache.bcel.classfile.RecordComponentInfo;
import org.apache.bcel.classfile.RuntimeInvisibleAnnotations;
import org.apache.bcel.classfile.RuntimeVisibleAnnotations;
import org.apache.commons.lang3.ArrayUtils;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.model.classfile.ClassFile;
import org.jd.core.v1.model.javasyntax.CompilationUnit;
import org.jd.core.v1.model.javasyntax.declaration.Declaration;
import org.jd.core.v1.model.javasyntax.declaration.ExpressionVariableInitializer;
import org.jd.core.v1.model.javasyntax.declaration.FieldDeclarator;
import org.jd.core.v1.model.javasyntax.declaration.ModuleDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.RecordDeclaration.RecordComponent;
import org.jd.core.v1.model.javasyntax.declaration.TypeDeclaration;
import org.jd.core.v1.model.javasyntax.expression.DoubleConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.FieldReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.FloatConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.IntegerConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.LongConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.ObjectTypeReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.StringConstantExpression;
import org.jd.core.v1.model.javasyntax.reference.BaseAnnotationReference;
import org.jd.core.v1.model.javasyntax.reference.BaseElementValue;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.BaseTypeParameter;
import org.jd.core.v1.model.javasyntax.type.GenericType;
import org.jd.core.v1.model.javasyntax.type.InnerObjectType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.model.javasyntax.type.TypeArgument;
import org.jd.core.v1.model.javasyntax.type.TypeParameter;
import org.jd.core.v1.model.javasyntax.type.TypeParameterWithTypeBounds;
import org.jd.core.v1.model.javasyntax.type.TypeParameters;
import org.jd.core.v1.model.javasyntax.type.Types;
import org.jd.core.v1.model.message.DecompileContext;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileAnnotationDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileBodyDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileClassDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileConstructorDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileConstructorOrMethodDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileEnumDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileFieldDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileInterfaceDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileMethodDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileRecordDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileStaticInitializerDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileTypeDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.AnnotationConverter;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.OverrideMethodFinder;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeAnnotationReader;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.RecordHelper;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.PopulateBindingsWithTypeParameterVisitor;
import org.jd.core.v1.util.DefaultList;
import org.jd.core.v1.util.StringConstants;

/**
 * Convert ClassFile model to Java syntax model.<br><br>
 *
 * Input:  {@link org.jd.core.v1.model.classfile.ClassFile}<br>
 * Output: {@link org.jd.core.v1.model.javasyntax.CompilationUnit}<br>
 */
public class ConvertClassFileProcessor {
    private final PopulateBindingsWithTypeParameterVisitor populateBindingsWithTypeParameterVisitor = new PopulateBindingsWithTypeParameterVisitor() {
        @Override
        public void visit(TypeParameter parameter) {
            bindings.put(parameter.getIdentifier(), new GenericType(parameter.getIdentifier()));
        }
        @Override
        public void visit(TypeParameterWithTypeBounds parameter) {
            bindings.put(parameter.getIdentifier(), new GenericType(parameter.getIdentifier()));
            typeBounds.put(parameter.getIdentifier(), parameter.getTypeBounds());
        }
    };

    public CompilationUnit process(ClassFile classFile, TypeMaker typeMaker, DecompileContext decompileContext) {
        AnnotationConverter annotationConverter = new AnnotationConverter(typeMaker);
        if (!decompileContext.isRealignLineNumbers() && decompileContext.getLoader() != null) {
            annotationConverter.enableOverrideInference(new OverrideMethodFinder(decompileContext.getLoader()));
        }
        TypeDeclaration typeDeclaration;

        Loader loader = decompileContext.getLoader();
        if (classFile.isEnum()) {
            typeDeclaration = convertEnumDeclaration(typeMaker, annotationConverter, classFile, null, loader);
        } else if (classFile.isAnnotation()) {
            typeDeclaration = convertAnnotationDeclaration(typeMaker, annotationConverter, classFile, null, loader);
        } else if (classFile.isModule()) {
            typeDeclaration = convertModuleDeclaration(classFile);
        } else if (classFile.isInterface()) {
            typeDeclaration = convertInterfaceDeclaration(typeMaker, annotationConverter, classFile, null, loader);
        } else if (classFile.isRecord()) {
            typeDeclaration = convertRecordDeclaration(typeMaker, annotationConverter, classFile, null, loader);
        } else {
            typeDeclaration = convertClassDeclaration(typeMaker, annotationConverter, classFile, null, loader);
        }

        applyNonSealedFlags(classFile, typeDeclaration, loader);

        decompileContext.setMajorVersion(classFile.getMajorVersion());
        decompileContext.setMinorVersion(classFile.getMinorVersion());
        return new CompilationUnit(typeDeclaration);
    }

    protected ClassFileInterfaceDeclaration convertInterfaceDeclaration(TypeMaker parser, AnnotationConverter converter, ClassFile classFile, ClassFileBodyDeclaration outerClassFileBodyDeclaration, Loader loader) {
        BaseAnnotationReference annotationReferences = convertAnnotationReferences(converter, classFile);
        TypeMaker.TypeTypes typeTypes = parser.parseClassFileSignature(classFile);
        ClassFileBodyDeclaration bodyDeclaration = convertBodyDeclaration(parser, converter, classFile, typeTypes.getTypeParameters(), outerClassFileBodyDeclaration, loader);

        return new ClassFileInterfaceDeclaration(
                annotationReferences, declarationFlags(classFile),
                typeTypes.getThisType().getInternalName(), typeTypes.getThisType().getName(),
                withBoundAnnotations(converter, typeTypes.getTypeParameters(), classFile), typeTypes.getInterfaces(), convertPermittedSubclasses(parser, classFile), bodyDeclaration);
    }

    protected ClassFileEnumDeclaration convertEnumDeclaration(TypeMaker parser, AnnotationConverter converter, ClassFile classFile, ClassFileBodyDeclaration outerClassFileBodyDeclaration, Loader loader) {
        BaseAnnotationReference annotationReferences = convertAnnotationReferences(converter, classFile);
        TypeMaker.TypeTypes typeTypes = parser.parseClassFileSignature(classFile);
        ClassFileBodyDeclaration bodyDeclaration = convertBodyDeclaration(parser, converter, classFile, typeTypes.getTypeParameters(), outerClassFileBodyDeclaration, loader);

        return new ClassFileEnumDeclaration(
                annotationReferences, classFile.getAccessFlags(),
                typeTypes.getThisType().getInternalName(), typeTypes.getThisType().getName(),
                typeTypes.getInterfaces(), bodyDeclaration);
    }

    protected ClassFileAnnotationDeclaration convertAnnotationDeclaration(TypeMaker parser, AnnotationConverter converter, ClassFile classFile, ClassFileBodyDeclaration outerClassFileBodyDeclaration, Loader loader) {
        BaseAnnotationReference annotationReferences = convertAnnotationReferences(converter, classFile);
        TypeMaker.TypeTypes typeTypes = parser.parseClassFileSignature(classFile);
        ClassFileBodyDeclaration bodyDeclaration = convertBodyDeclaration(parser, converter, classFile, typeTypes.getTypeParameters(), outerClassFileBodyDeclaration, loader);

        return new ClassFileAnnotationDeclaration(
                annotationReferences, classFile.getAccessFlags(),
                typeTypes.getThisType().getInternalName(), typeTypes.getThisType().getName(),
                bodyDeclaration);
    }

    protected ClassFileClassDeclaration convertClassDeclaration(TypeMaker parser, AnnotationConverter converter, ClassFile classFile, ClassFileBodyDeclaration outerClassFileBodyDeclaration, Loader loader) {
        BaseAnnotationReference annotationReferences = convertAnnotationReferences(converter, classFile);
        TypeMaker.TypeTypes typeTypes = parser.parseClassFileSignature(classFile);
        ClassFileBodyDeclaration bodyDeclaration = convertBodyDeclaration(parser, converter, classFile, typeTypes.getTypeParameters(), outerClassFileBodyDeclaration, loader);
        ObjectType superType = accessibleInnerSuperType(parser, classFile, outerClassFileBodyDeclaration, typeTypes.getSuperType(), loader);

        return new ClassFileClassDeclaration(
                annotationReferences, declarationFlags(classFile),
                typeTypes.getThisType().getInternalName(), typeTypes.getThisType().getName(),
                withBoundAnnotations(converter, typeTypes.getTypeParameters(), classFile), superType,
                typeTypes.getInterfaces(), convertPermittedSubclasses(parser, classFile), bodyDeclaration);
    }

    private static ObjectType accessibleInnerSuperType(
            TypeMaker parser, ClassFile classFile, ClassFileBodyDeclaration outerBody, ObjectType superType, Loader loader) {
        if (outerBody == null || !(superType instanceof InnerObjectType innerSuper)) {
            return superType;
        }
        ObjectType outerType = innerSuper.getOuterType();
        String clientPackage = packageOf(classFile.getInternalTypeName());
        if (packageOf(outerType.getInternalName()).equals(clientPackage) || isPublicType(loader, outerType.getInternalName())) {
            return superType;
        }
        ObjectType enclosingSuperType = parser.parseClassFileSignature(outerBody.getClassFile()).getSuperType();
        ObjectType accessibleOuter = findAccessibleOuterType(
                parser, loader, enclosingSuperType, outerType, innerSuper.getName(), clientPackage);
        if (accessibleOuter == null) {
            return superType;
        }
        if (isStaticMember(loader, innerSuper.getInternalName())) {
            accessibleOuter = accessibleOuter.createType(null);
        }
        return new InnerObjectType(
                innerSuper.getInternalName(),
                accessibleOuter.getQualifiedName() + "." + innerSuper.getName(),
                innerSuper.getName(),
                innerSuper.getTypeArguments(),
                innerSuper.getDimension(),
                accessibleOuter);
    }

    private static ObjectType findAccessibleOuterType(
            TypeMaker parser, Loader loader, ObjectType candidate, ObjectType outerType, String memberName, String clientPackage) {
        while (candidate != null && !"java/lang/Object".equals(candidate.getInternalName())) {
            String candidateName = candidate.getInternalName();
            JavaClass candidateClass = loadJavaClass(loader, candidateName);
            if (candidateClass == null) {
                return null;
            }
            if (isAccessibleFrom(candidateClass, candidateName, clientPackage)
                    && !loader.canLoad(candidateName + "$" + memberName)
                    && parser.isRawTypeAssignable(outerType, candidate)
                    && hasMatchingOuterTypeArguments(outerType, candidate)) {
                return candidate;
            }
            TypeMaker.TypeTypes candidateTypes = parser.makeTypeTypes(candidateName);
            candidate = candidateTypes != null ? candidateTypes.getSuperType() : null;
        }
        return null;
    }

    private static boolean hasMatchingOuterTypeArguments(ObjectType outerType, ObjectType candidate) {
        return outerType.getTypeArguments() == null
                || candidate.getTypeArguments() == null
                || outerType.getTypeArguments().equals(candidate.getTypeArguments());
    }

    private static boolean isStaticMember(Loader loader, String internalName) {
        JavaClass jc = loadJavaClass(loader, internalName);
        InnerClasses innerClasses = jc != null ? jc.getAttribute(Const.ATTR_INNER_CLASSES) : null;
        return innerClasses != null && Arrays.stream(innerClasses.getInnerClasses())
                .anyMatch(ic -> ic.getInnerClassIndex() == jc.getClassNameIndex() && (ic.getInnerAccessFlags() & Const.ACC_STATIC) != 0);
    }

    private static boolean isAccessibleFrom(JavaClass jc, String internalName, String clientPackage) {
        return (jc.getAccessFlags() & Const.ACC_PUBLIC) != 0 || packageOf(internalName).equals(clientPackage);
    }

    private static String packageOf(String internalName) {
        return internalName.substring(0, Math.max(0, internalName.lastIndexOf('/')));
    }

    private static boolean isPublicType(Loader loader, String internalName) {
        JavaClass jc = loadJavaClass(loader, internalName);
        return jc == null || (jc.getAccessFlags() & Const.ACC_PUBLIC) != 0;
    }

    private static JavaClass loadJavaClass(Loader loader, String internalName) {
        try {
            return loader.canLoad(internalName)
                    ? new ClassParser(new ByteArrayInputStream(loader.load(internalName)), internalName).parse()
                    : null;
        } catch (IOException ignored) {
            return null;
        }
    }

    private int declarationFlags(ClassFile classFile) {
        return classFile.getAccessFlags() | (classFile.getAttribute(Const.ATTR_PERMITTED_SUBCLASSES) == null ? 0 : Declaration.FLAG_SEALED);
    }

    private BaseType convertPermittedSubclasses(TypeMaker parser, ClassFile classFile) {
        PermittedSubclasses attribute = classFile.getAttribute(Const.ATTR_PERMITTED_SUBCLASSES);
        if (attribute == null || attribute.getNumberClasses() == 0) {
            return null;
        }

        int[] classes = attribute.getClasses();
        ConstantPool pool = classFile.getConstantPool();
        if (classes.length == 1) {
            return parser.makeFromInternalTypeName(pool.getConstantString(classes[0], Const.CONSTANT_Class));
        }

        Types types = new Types(classes.length);
        for (int index : classes) {
            types.add(parser.makeFromInternalTypeName(pool.getConstantString(index, Const.CONSTANT_Class)));
        }
        return types;
    }

    private void applyNonSealedFlags(ClassFile classFile, TypeDeclaration declaration, Loader loader) {
        if ((declaration instanceof ClassFileClassDeclaration || declaration instanceof ClassFileInterfaceDeclaration)
                && (declaration.getFlags() & Const.ACC_FINAL) == 0
                && classFile.getAttribute(Const.ATTR_PERMITTED_SUBCLASSES) == null
                && isPermittedByParent(classFile, loader)) {
            if (declaration instanceof ClassFileClassDeclaration classDeclaration) {
                classDeclaration.setFlags(classDeclaration.getFlags() | Declaration.FLAG_NON_SEALED);
            } else {
                ClassFileInterfaceDeclaration interfaceDeclaration = (ClassFileInterfaceDeclaration) declaration;
                interfaceDeclaration.setFlags(interfaceDeclaration.getFlags() | Declaration.FLAG_NON_SEALED);
            }
        }

        if (declaration.getBodyDeclaration() instanceof ClassFileBodyDeclaration body
                && body.getInnerTypeDeclarations() != null) {
            for (ClassFileTypeDeclaration inner : body.getInnerTypeDeclarations()) {
                if (inner.getBodyDeclaration() instanceof ClassFileBodyDeclaration innerBody) {
                    applyNonSealedFlags(innerBody.getClassFile(), (TypeDeclaration) inner, loader);
                }
            }
        }
    }

    public static boolean isPermittedByParent(ClassFile classFile, Loader loader) {
        if (loader == null) {
            return false;
        }
        String childName = classFile.getInternalTypeName();
        List<String> parents = new ArrayList<>();
        if (classFile.getSuperclassNameIndex() != 0) {
            parents.add(classFile.getSuperTypeName());
        }
        Collections.addAll(parents, classFile.getInterfaceTypeNames());

        for (String parent : parents) {
            try {
                JavaClass parentClass = loadPotentialSealedParent(loader, parent);
                if (parentClass != null && isListedAsPermitted(parentClass, childName)) {
                    return true;
                }
            } catch (IOException | RuntimeException e) {
                // The parent may be unavailable or malformed; leave the modifier unspecified.
            }
        }
        return false;
    }

    private static JavaClass loadPotentialSealedParent(Loader loader, String parent) throws IOException {
        if (!loader.canLoad(parent)) {
            return null;
        }
        byte[] bytes = loader.load(parent);
        if (bytes.length < 8 || (((bytes[6] & 0xFF) << 8) | (bytes[7] & 0xFF)) < Const.MAJOR_15) {
            return null;
        }
        return new ClassParser(new ByteArrayInputStream(bytes), parent).parse();
    }

    private static boolean isListedAsPermitted(JavaClass parentClass, String childName) {
        PermittedSubclasses permitted = parentClass.getAttribute(Const.ATTR_PERMITTED_SUBCLASSES);
        if (permitted == null) {
            return false;
        }
        for (int index : permitted.getClasses()) {
            if (childName.equals(parentClass.getConstantPool().getConstantString(index, Const.CONSTANT_Class))) {
                return true;
            }
        }
        return false;
    }

    protected ClassFileRecordDeclaration convertRecordDeclaration(TypeMaker parser, AnnotationConverter converter, ClassFile classFile, ClassFileBodyDeclaration outerClassFileBodyDeclaration, Loader loader) {
        BaseAnnotationReference annotationReferences = convertAnnotationReferences(converter, classFile);
        TypeMaker.TypeTypes typeTypes = parser.parseClassFileSignature(classFile);
        List<RecordComponent> recordComponents = convertRecordComponents(parser, converter, classFile);
        ClassFileBodyDeclaration bodyDeclaration = convertBodyDeclaration(parser, converter, classFile, typeTypes.getTypeParameters(), outerClassFileBodyDeclaration, loader);

        return new ClassFileRecordDeclaration(
                annotationReferences, classFile.getAccessFlags(),
                typeTypes.getThisType().getInternalName(), typeTypes.getThisType().getName(),
                withBoundAnnotations(converter, typeTypes.getTypeParameters(), classFile), recordComponents,
                typeTypes.getInterfaces(), bodyDeclaration);
    }

    protected ClassFileBodyDeclaration convertBodyDeclaration(TypeMaker parser, AnnotationConverter converter, ClassFile classFile, BaseTypeParameter typeParameters, ClassFileBodyDeclaration outerClassFileBodyDeclaration, Loader loader) {
        Map<String, TypeArgument> bindings;
        Map<String, BaseType> typeBounds;

        if (!classFile.isStatic() && outerClassFileBodyDeclaration != null) {
            bindings = outerClassFileBodyDeclaration.getBindings();
            typeBounds = outerClassFileBodyDeclaration.getTypeBounds();
        } else {
            bindings = Collections.emptyMap();
            typeBounds = Collections.emptyMap();
        }

        if (typeParameters != null) {
            bindings=new HashMap<>(bindings);
            typeBounds=new HashMap<>(typeBounds);
            populateBindingsWithTypeParameterVisitor.init(bindings, typeBounds);
            typeParameters.accept(populateBindingsWithTypeParameterVisitor);
        }

        ClassFileBodyDeclaration bodyDeclaration = new ClassFileBodyDeclaration(classFile, bindings, typeBounds, outerClassFileBodyDeclaration);

        bodyDeclaration.setFieldDeclarations(convertFields(parser, converter, classFile));
        bodyDeclaration.setMethodDeclarations(convertMethods(parser, converter, bodyDeclaration, classFile));
        bodyDeclaration.setInnerTypeDeclarations(convertInnerTypes(parser, converter, classFile, bodyDeclaration, loader));

        return bodyDeclaration;
    }

    protected List<ClassFileFieldDeclaration> convertFields(TypeMaker parser, AnnotationConverter converter, ClassFile classFile) {
        Field[] fields = classFile.getFields();

        DefaultList<ClassFileFieldDeclaration> list = new DefaultList<>(fields.length);
        BaseAnnotationReference annotationReferences;
        Type typeField;
        ExpressionVariableInitializer variableInitializer;
        FieldDeclarator fieldDeclarator;
        for (Field field : fields) {
            annotationReferences = convertAnnotationReferences(converter, field);
            typeField = parser.parseFieldSignature(classFile, field);
            annotationReferences = withTypeAnnotations(converter, annotationReferences, field, typeField);
            variableInitializer = convertFieldInitializer(field, typeField);
            fieldDeclarator = new FieldDeclarator(field.getName(), variableInitializer);
            if (!classFile.isRecord() || field.isStatic()) {
                list.add(new ClassFileFieldDeclaration(annotationReferences, field.getAccessFlags(), typeField, fieldDeclarator));
            }
        }
        return list;
    }

    protected List<RecordComponent> convertRecordComponents(TypeMaker parser, AnnotationConverter converter, ClassFile classFile) {
        List<RecordComponent> recordComponents = new ArrayList<>();
        org.apache.bcel.classfile.Record recordAttribute = classFile.getAttribute(Const.ATTR_RECORD);
        BaseAnnotationReference annotationReferences;
        RecordComponentInfo[] recordComponentInfos = recordAttribute.getComponents();
        if (recordComponentInfos != null) {
            boolean varargsRecord = Stream.of(classFile.getMethods()).anyMatch(method -> (method.getAccessFlags() & Const.ACC_VARARGS) != 0
                    && !RecordHelper.canonicalConstructorParameterNames(classFile, method).isEmpty());

            for (RecordComponentInfo recordComponentInfo : recordComponentInfos) {
                annotationReferences = convertAnnotationReferences(converter, recordComponentInfo);
                int index = recordComponentInfo.getIndex();
                int descriptorIndex = recordComponentInfo.getDescriptorIndex();
                String recordComponentName = classFile.getConstantPool().getConstantString(index, Const.CONSTANT_Utf8);
                String recordComponentSignature = classFile.getConstantPool().getConstantString(descriptorIndex, Const.CONSTANT_Utf8);
                // the generic type ('T', 'List<K>') is in the signature of the component, the descriptor is its erasure
                Type recordComponentType = parser.makeFromSignature(Stream.of(recordComponentInfo.getAttributes())
                        .filter(org.apache.bcel.classfile.Signature.class::isInstance)
                        .map(attribute -> ((org.apache.bcel.classfile.Signature) attribute).getSignature())
                        .findAny()
                        .orElse(recordComponentSignature));
                annotationReferences = converter.withMarkers(annotationReferences,
                        TypeAnnotationReader.of(recordComponentInfo.getAttributes()).getDeclarationAnnotations(), recordComponentType);
                boolean varargs = varargsRecord && recordComponents.size() == recordComponentInfos.length - 1;
                recordComponents.add(new RecordComponent(annotationReferences, recordComponentType, varargs, recordComponentName));
            }
        }
        return recordComponents;
    }

    protected List<ClassFileConstructorOrMethodDeclaration> convertMethods(TypeMaker parser, AnnotationConverter converter, ClassFileBodyDeclaration bodyDeclaration, ClassFile classFile) {
        Method[] methods = classFile.getMethods();
        Set<Method> compactConstructors = new HashSet<>();
        if (classFile.isRecord()) {
            methods = RecordHelper.removeImplicitDefaultRecordMethods(classFile, compactConstructors);
        }
        DefaultList<ClassFileConstructorOrMethodDeclaration> list = new DefaultList<>(methods.length);
        String name;
        BaseAnnotationReference annotationReferences;
        BaseElementValue defaultAnnotationValue;
        TypeMaker.MethodTypes methodTypes;
        Map<String, TypeArgument> bindings;
        Map<String, BaseType> typeBounds;
        Code code;
        int firstLineNumber;
        for (Method method : methods) {
            name = method.getName();
            annotationReferences = converter.withOverride(convertAnnotationReferences(converter, method), classFile, method);
            AnnotationDefault annotationDefault = (AnnotationDefault) Stream.of(method.getAttributes()).filter(AnnotationDefault.class::isInstance).findAny().orElse(null);
            defaultAnnotationValue = null;

            if (annotationDefault != null) {
                defaultAnnotationValue = converter.convert(annotationDefault.getDefaultValue());
            }

            methodTypes = parser.parseMethodSignature(classFile, method);
            annotationReferences = withTypeAnnotations(converter, annotationReferences, method, methodTypes.getReturnedType());
            if ((method.getAccessFlags() & Const.ACC_STATIC) == 0) {
                bindings = bodyDeclaration.getBindings();
                typeBounds = bodyDeclaration.getTypeBounds();
            } else {
                bindings = Collections.emptyMap();
                typeBounds = Collections.emptyMap();
            }

            if (methodTypes.getTypeParameters() != null) {
                bindings=new HashMap<>(bindings);
                typeBounds=new HashMap<>(typeBounds);
                populateBindingsWithTypeParameterVisitor.init(bindings, typeBounds);
                methodTypes.getTypeParameters().accept(populateBindingsWithTypeParameterVisitor);
           }

            code = method.getCode();
            firstLineNumber = 0;

            if (code != null) {
                LineNumberTable lineNumberTable = code.getLineNumberTable();
                if (lineNumberTable != null) {
                    firstLineNumber = lineNumberTable.getLineNumberTable()[0].getLineNumber();
                }
            }

            if (StringConstants.INSTANCE_CONSTRUCTOR.equals(name)) {
                if (compactConstructors.contains(method)) {
                    list.add(new ClassFileRecordConstructorDeclaration(
                            bodyDeclaration, classFile, method, annotationReferences, withBoundAnnotations(converter, methodTypes.getTypeParameters(), method),
                            methodTypes.getParameterTypes(), methodTypes.getExceptionTypes(), bindings, typeBounds, firstLineNumber));
                } else {
                    list.add(new ClassFileConstructorDeclaration(
                            bodyDeclaration, classFile, method, annotationReferences, withBoundAnnotations(converter, methodTypes.getTypeParameters(), method),
                            methodTypes.getParameterTypes(), methodTypes.getExceptionTypes(), bindings, typeBounds, firstLineNumber));
                }
            } else if (StringConstants.CLASS_CONSTRUCTOR.equals(name)) {
                list.add(new ClassFileStaticInitializerDeclaration(bodyDeclaration, classFile, method, bindings, typeBounds, firstLineNumber));
            } else {
                ClassFileMethodDeclaration methodDeclaration = new ClassFileMethodDeclaration(
                        bodyDeclaration, classFile, method, annotationReferences, name, withBoundAnnotations(converter, methodTypes.getTypeParameters(), method),
                        methodTypes.getReturnedType(), methodTypes.getParameterTypes(), methodTypes.getExceptionTypes(), defaultAnnotationValue,
                        bindings, typeBounds, firstLineNumber);
                if (classFile.isInterface()) {
                    // For interfaces, add 'default' access flag on public methods
                    if (methodDeclaration.getFlags() == Const.ACC_PUBLIC) {
                        methodDeclaration.setFlags(Const.ACC_PUBLIC|Declaration.FLAG_DEFAULT);
                    }
                    if (methodDeclaration.getFlags() == (Const.ACC_PUBLIC|Const.ACC_VARARGS)) {
                        methodDeclaration.setFlags(Const.ACC_PUBLIC|Const.ACC_VARARGS|Declaration.FLAG_DEFAULT);
                    }
                }
                list.add(methodDeclaration);
            }
        }
        return list;
    }

    protected List<ClassFileTypeDeclaration> convertInnerTypes(TypeMaker parser, AnnotationConverter converter, ClassFile classFile, ClassFileBodyDeclaration outerClassFileBodyDeclaration, Loader loader) {
        List<ClassFile> innerClassFiles = classFile.getInnerClassFiles();

        if (innerClassFiles == null) {
            return null;
        }
        DefaultList<ClassFileTypeDeclaration> list = new DefaultList<>(innerClassFiles.size());
        ClassFileTypeDeclaration innerTypeDeclaration;
        for (ClassFile innerClassFile : innerClassFiles) {
            if (innerClassFile.isEnum()) {
                innerTypeDeclaration = convertEnumDeclaration(parser, converter, innerClassFile, outerClassFileBodyDeclaration, loader);
            } else if (innerClassFile.isAnnotation()) {
                innerTypeDeclaration = convertAnnotationDeclaration(parser, converter, innerClassFile, outerClassFileBodyDeclaration, loader);
            } else if (innerClassFile.isInterface()) {
                innerTypeDeclaration = convertInterfaceDeclaration(parser, converter, innerClassFile, outerClassFileBodyDeclaration, loader);
            } else if (innerClassFile.isRecord()) {
                innerTypeDeclaration = convertRecordDeclaration(parser, converter, innerClassFile, outerClassFileBodyDeclaration, loader);
            } else {
                innerTypeDeclaration = convertClassDeclaration(parser, converter, innerClassFile, outerClassFileBodyDeclaration, loader);
            }

            list.add(innerTypeDeclaration);
        }
        return list;
    }

    protected BaseAnnotationReference convertAnnotationReferences(AnnotationConverter converter, ClassFile classFile) {
        Annotations visible = classFile.getAttribute(Const.ATTR_RUNTIME_VISIBLE_ANNOTATIONS);
        Annotations invisibles = classFile.getAttribute(Const.ATTR_RUNTIME_INVISIBLE_ANNOTATIONS);

        AnnotationEntry[] visibleEntries = visible == null ? null : visible.getAnnotationEntries();
        AnnotationEntry[] invisibleEntries = invisibles == null ? null : invisibles.getAnnotationEntries();

        return converter.convert(visibleEntries, invisibleEntries);
    }

    protected BaseAnnotationReference convertAnnotationReferences(AnnotationConverter converter, FieldOrMethod fieldOrMethod) {
        Annotations visible = fieldOrMethod.getAttribute(Const.ATTR_RUNTIME_VISIBLE_ANNOTATIONS);
        Annotations invisibles = fieldOrMethod.getAttribute(Const.ATTR_RUNTIME_INVISIBLE_ANNOTATIONS);

        AnnotationEntry[] visibleEntries = visible == null ? null : visible.getAnnotationEntries();
        AnnotationEntry[] invisibleEntries = invisibles == null ? null : invisibles.getAnnotationEntries();

        return converter.convert(visibleEntries, invisibleEntries);
    }

    /** The type parameters as the declaration writes them: 'K extends @Nullable Object' keeps the annotation of its bound */
    protected BaseTypeParameter withBoundAnnotations(AnnotationConverter converter, BaseTypeParameter typeParameters, ClassFile classFile) {
        org.apache.bcel.classfile.Signature signature = classFile.getAttribute(Const.ATTR_SIGNATURE);

        return withBoundAnnotations(converter, typeParameters, TypeAnnotationReader.of(classFile.getAttributes()),
                signature == null ? null : signature.getSignature());
    }

    protected BaseTypeParameter withBoundAnnotations(AnnotationConverter converter, BaseTypeParameter typeParameters, Method method) {
        return withBoundAnnotations(converter, typeParameters, TypeAnnotationReader.of(method), method.getGenericSignature());
    }

    private BaseTypeParameter withBoundAnnotations(AnnotationConverter converter, BaseTypeParameter typeParameters, TypeAnnotationReader reader, String signature) {
        if (typeParameters == null || !reader.hasBoundAnnotations()) {
            return typeParameters;
        }
        TypeParameters annotated = new TypeParameters();
        Set<Integer> objectClassBounds = typeParametersWithObjectClassBound(signature);
        Set<Integer> withoutClassBound = typeParametersWithoutClassBound(signature);
        int index = 0;

        for (TypeParameter typeParameter : typeParameters) {
            List<String> markers = withoutClassBound.contains(index) ? reader.getInterfaceBoundAnnotations(index) : reader.getBoundAnnotations(index);

            annotated.add(withBoundAnnotations(converter, typeParameter, markers, objectClassBounds.contains(index)));
            index++;
        }
        return annotated.size() == 1 ? annotated.getFirst() : annotated;
    }

    /**
     * The annotation is the one of the class bound, whether or not interfaces follow it ('T extends @A Object & Serializable'): the bounds the
     * type maker returns do not have an explicit Object class bound, so it is put back in front of the interfaces.
     */
    private TypeParameter withBoundAnnotations(AnnotationConverter converter, TypeParameter typeParameter, List<String> markers, boolean objectClassBound) {
        BaseType bound = typeParameter instanceof TypeParameterWithTypeBounds withBounds ? withBounds.getTypeBounds() : ObjectType.TYPE_OBJECT;

        if (objectClassBound && !ObjectType.TYPE_OBJECT.equals(bound)) {
            Types bounds = new Types();

            bounds.add(ObjectType.TYPE_OBJECT);
            bound.forEach(bounds::add);
            bound = bounds;
        }

        BaseAnnotationReference references = converter.withMarkers(null, markers, bound.getFirst());

        return references == null ? typeParameter : new TypeParameterWithTypeBounds(typeParameter.getIdentifier(), bound, references);
    }

    /** @return the indexes of the type parameters of a generic signature whose first bound is an interface: 'C::Ljava/io/Closeable;' */
    private static Set<Integer> typeParametersWithoutClassBound(String signature) {
        Set<Integer> indexes = new HashSet<>();

        if (signature == null || !signature.startsWith("<")) {
            return indexes;
        }
        int position = 1;
        int index = 0;

        while (position < signature.length() && signature.charAt(position) != '>') {
            position = signature.indexOf(':', position) + 1;
            if (position == 0) {
                break;
            }
            if (signature.charAt(position) == ':') {
                indexes.add(index);
            } else {
                position = endOfFieldTypeSignature(signature, position);
            }
            while (position < signature.length() && signature.charAt(position) == ':') {
                position = endOfFieldTypeSignature(signature, position + 1);
            }
            index++;
        }
        return indexes;
    }

    /** @return the indexes of the type parameters of a generic signature (the one of a class or a method) whose class bound is Object: 'T:Ljava/lang/Object;:Ljava/io/Serializable;' */
    private static Set<Integer> typeParametersWithObjectClassBound(String signature) {
        Set<Integer> indexes = new HashSet<>();

        if (signature == null || !signature.startsWith("<")) {
            return indexes;
        }
        int position = 1;
        int index = 0;

        while (position < signature.length() && signature.charAt(position) != '>') {
            position = signature.indexOf(':', position) + 1;
            if (position == 0) {
                break;
            }
            if (signature.charAt(position) != ':') {
                int end = endOfFieldTypeSignature(signature, position);

                if ("Ljava/lang/Object;".equals(signature.substring(position, end))) {
                    indexes.add(index);
                }
                position = end;
            }
            while (position < signature.length() && signature.charAt(position) == ':') {
                position = endOfFieldTypeSignature(signature, position + 1);
            }
            index++;
        }
        return indexes;
    }

    private static int endOfFieldTypeSignature(String signature, int start) {
        int position = start;
        int depth = 0;

        while (signature.charAt(position) == '[') {
            position++;
        }
        for (; position < signature.length(); position++) {
            char c = signature.charAt(position);

            if (c == '<') {
                depth++;
            } else if (c == '>') {
                depth--;
            } else if (c == ';' && depth == 0) {
                return position + 1;
            }
        }
        return position;
    }

    /** '@Nullable' on the type of a field or of the result of a method is a type annotation, kept apart in the class file */
    protected BaseAnnotationReference withTypeAnnotations(AnnotationConverter converter, BaseAnnotationReference references, FieldOrMethod fieldOrMethod, Type type) {
        if (fieldOrMethod instanceof Method method && Const.CONSTRUCTOR_NAME.equals(method.getName())) {
            return references;
        }
        return converter.withMarkers(references, TypeAnnotationReader.of(fieldOrMethod).getDeclarationAnnotations(), type);
    }

    protected BaseAnnotationReference convertAnnotationReferences(AnnotationConverter converter, RecordComponentInfo recordComponentInfo) {
        Annotations visible = (Annotations) Stream.of(recordComponentInfo.getAttributes()).filter(RuntimeVisibleAnnotations.class::isInstance).findAny().orElse(null);
        Annotations invisibles = (Annotations) Stream.of(recordComponentInfo.getAttributes()).filter(RuntimeInvisibleAnnotations.class::isInstance).findAny().orElse(null);

        AnnotationEntry[] visibleEntries = visible == null ? null : visible.getAnnotationEntries();
        AnnotationEntry[] invisibleEntries = invisibles == null ? null : invisibles.getAnnotationEntries();

        return converter.convert(visibleEntries, invisibleEntries);
    }

    protected ExpressionVariableInitializer convertFieldInitializer(Field field, Type typeField) {
        ConstantValue acv = field.getConstantValue();
        if (acv == null) {
            return null;
        }
        Constant constantValue = acv.getConstantPool().getConstant(acv.getConstantValueIndex());
        Expression expression = switch (constantValue.getTag()) {
            case Const.CONSTANT_Integer -> new IntegerConstantExpression(typeField, ((ConstantInteger)constantValue).getBytes());
            case Const.CONSTANT_Float -> new FloatConstantExpression(((ConstantFloat)constantValue).getBytes());
            case Const.CONSTANT_Long -> new LongConstantExpression(((ConstantLong)constantValue).getBytes());
            case Const.CONSTANT_Double -> convertDoubleConstant(((ConstantDouble)constantValue).getBytes());
            case Const.CONSTANT_String -> new StringConstantExpression(((ConstantString)constantValue).getBytes(acv.getConstantPool()));
            default -> throw new ConvertClassFileException("Invalid attributes");
        };
        return new ExpressionVariableInitializer(expression);
    }

    private static Expression convertDoubleConstant(double value) {
        String name;
        if (Double.compare(value, Double.NEGATIVE_INFINITY) == 0) {
            name = "NEGATIVE_INFINITY";
        } else if (Double.compare(value, Double.POSITIVE_INFINITY) == 0) {
            name = "POSITIVE_INFINITY";
        } else if (Double.isNaN(value)) {
            name = "NaN";
        } else {
            return new DoubleConstantExpression(value);
        }

        return new FieldReferenceExpression(
                org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_DOUBLE,
                new ObjectTypeReferenceExpression(ObjectType.TYPE_DOUBLE),
                StringConstants.JAVA_LANG_DOUBLE, name, "D");
    }

    protected ModuleDeclaration convertModuleDeclaration(ClassFile classFile) {
        Module attributeModule = classFile.getAttribute(Const.ATTR_MODULE);
        final String[] usedClassNames = attributeModule.getUsedClassNames(classFile.getConstantPool(), false);
        List<ModuleDeclaration.ModuleInfo> requires = convertModuleRequiresToModuleInfo(attributeModule.getRequiresTable(), classFile.getConstantPool());
        List<ModuleDeclaration.PackageInfo> exports = convertModuleExportsToPackageInfo(attributeModule.getExportsTable(), classFile.getConstantPool());
        List<ModuleDeclaration.PackageInfo> opens = convertModuleOpensToPackageInfo(attributeModule.getOpensTable(), classFile.getConstantPool());
        DefaultList<String> uses = new DefaultList<>(usedClassNames);
        List<ModuleDeclaration.ServiceInfo> provides = convertModuleProvidesToServiceInfo(attributeModule.getProvidesTable(), classFile.getConstantPool());

        int moduleFlags = attributeModule.getModuleFlags();
        String moduleName = attributeModule.getModuleName(classFile.getConstantPool());
        String moduleVersion = attributeModule.getVersion(classFile.getConstantPool());
        return new ModuleDeclaration(
                moduleFlags, classFile.getInternalTypeName(), moduleName,
                moduleVersion, requires, exports, opens, uses, provides);
    }

    protected List<ModuleDeclaration.ModuleInfo> convertModuleRequiresToModuleInfo(ModuleRequires[] moduleRequires, ConstantPool constantPool) {
        if (ArrayUtils.isEmpty(moduleRequires)) {
            return null;
        }
        DefaultList<ModuleDeclaration.ModuleInfo> list = new DefaultList<>(moduleRequires.length);
        for (ModuleRequires moduleRequire : moduleRequires) {
            int requiresFlags = moduleRequire.getRequiresFlags();
            String moduleName = moduleRequire.getModuleName(constantPool);
            String version = moduleRequire.getVersion(constantPool);
            list.add(new ModuleDeclaration.ModuleInfo(moduleName, requiresFlags, version));
        }
        return list;
    }

    protected List<ModuleDeclaration.PackageInfo> convertModuleOpensToPackageInfo(ModuleOpens[] moduleOpens, ConstantPool constantPool) {
        if (ArrayUtils.isEmpty(moduleOpens)) {
            return null;
        }
        DefaultList<ModuleDeclaration.PackageInfo> list = new DefaultList<>(moduleOpens.length);
        for (ModuleOpens moduleOpen : moduleOpens) {
            String[] toModuleNames = moduleOpen.getToModuleNames(constantPool);
            int opensFlags = moduleOpen.getOpensFlags();
            String packageName = moduleOpen.getPackageName(constantPool);
            list.add(new ModuleDeclaration.PackageInfo(packageName, opensFlags, new DefaultList<>(toModuleNames)));
        }
        return list;
    }

    protected List<ModuleDeclaration.PackageInfo> convertModuleExportsToPackageInfo(ModuleExports[] moduleExports, ConstantPool constantPool) {
        if (ArrayUtils.isEmpty(moduleExports)) {
            return null;
        }
        DefaultList<ModuleDeclaration.PackageInfo> list = new DefaultList<>(moduleExports.length);
        for (ModuleExports moduleExport : moduleExports) {
            String[] toModuleNames = moduleExport.getToModuleNames(constantPool);
            int exportsFlags = moduleExport.getExportsFlags();
            String packageName = moduleExport.getPackageName(constantPool);
			list.add(new ModuleDeclaration.PackageInfo(packageName, exportsFlags, new DefaultList<>(toModuleNames)));
        }
        return list;
    }

    protected List<ModuleDeclaration.ServiceInfo> convertModuleProvidesToServiceInfo(ModuleProvides[] moduleProvides, ConstantPool constantPool) {
        if (ArrayUtils.isEmpty(moduleProvides)) {
            return null;
        }
        DefaultList<ModuleDeclaration.ServiceInfo> list = new DefaultList<>(moduleProvides.length);
        for (ModuleProvides serviceInfo : moduleProvides) {
            String[] implementationClassNames = serviceInfo.getImplementationClassNames(constantPool, false);
            String interfaceName = serviceInfo.getInterfaceName(constantPool);
            list.add(new ModuleDeclaration.ServiceInfo(interfaceName, new DefaultList<>(implementationClassNames)));
        }
        return list;
    }
}
